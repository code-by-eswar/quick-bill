package com.quickbill.billing.service;

import com.quickbill.billing.dto.*;
import com.quickbill.billing.entity.Bill;
import com.quickbill.billing.entity.BillItem;
import com.quickbill.billing.entity.BillStatus;
import com.quickbill.billing.entity.PaymentMethod;
import com.quickbill.billing.repository.BillRepository;
import com.quickbill.cache.ProductCacheService;
import com.quickbill.exception.BadRequestException;
import com.quickbill.exception.InsufficientStockException;
import com.quickbill.exception.ResourceNotFoundException;
import com.quickbill.notification.RedisAlertService;
import com.quickbill.product.entity.Product;
import com.quickbill.product.repository.ProductRepository;
import com.quickbill.user.entity.User;
import com.quickbill.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BillService {

    private static final Logger log =
            LoggerFactory.getLogger(BillService.class);

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final DateTimeFormatter BILL_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final BillRepository billRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ProductCacheService productCacheService;
    private final RedisAlertService redisAlertService;

    @Transactional
    public BillResponse createBill(CreateBillRequest request, String cashierEmail) {
        User cashier = userRepository.findByEmail(cashierEmail)
                .filter(user -> Boolean.TRUE.equals(user.getIsActive()))
                .orElseThrow(() -> new ResourceNotFoundException("Active cashier not found"));

        Map<Long, Integer> requestedQuantities = aggregateItemQuantities(request.getItems());
        List<Long> sortedProductIds = requestedQuantities.keySet().stream().sorted().toList();

        // Lock products in deterministic ID order to prevent deadlocks during concurrent billing
        List<Product> lockedProducts = productRepository.findAllByIdInForUpdate(sortedProductIds);
        Map<Long, Product> productMap = lockedProducts.stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        for (Long productId : sortedProductIds) {
            Product product = productMap.get(productId);
            if (product == null || !Boolean.TRUE.equals(product.getIsActive())) {
                throw new ResourceNotFoundException("Product not found with id: " + productId);
            }
        }

        BigDecimal subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<BillItem> billItems = new ArrayList<>();

        for (Map.Entry<Long, Integer> entry : requestedQuantities.entrySet()) {
            Product product = productMap.get(entry.getKey());
            int qty = entry.getValue();

            if (product.getStockQuantity() < qty) {
                throw new InsufficientStockException(String.format(
                        "Insufficient stock for product '%s': available %d, requested %d",
                        product.getName(), product.getStockQuantity(), qty));
            }

            product.setStockQuantity(product.getStockQuantity() - qty);

            BigDecimal lineTotal = product.getSellingPrice()
                    .multiply(BigDecimal.valueOf(qty))
                    .setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(lineTotal);

            billItems.add(BillItem.builder()
                    .product(product)
                    .productName(product.getName())
                    .productBarcode(product.getBarcode())
                    .unitPrice(product.getSellingPrice())
                    .unitPurchasePrice(product.getPurchasePrice())
                    .quantity(qty)
                    .lineTotal(lineTotal)
                    .build());
        }

        BigDecimal discountAmount = defaultZero(request.getDiscountAmount());
        if (discountAmount.compareTo(subtotal) > 0) {
            throw new BadRequestException("Discount amount cannot exceed subtotal");
        }

        BigDecimal taxRate = defaultZero(request.getTaxRate());
        BigDecimal taxableAmount = subtotal.subtract(discountAmount);
        BigDecimal taxAmount = taxableAmount
                .multiply(taxRate)
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = taxableAmount.add(taxAmount)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal amountPaid = request.getAmountPaid().setScale(2, RoundingMode.HALF_UP);
        if (amountPaid.compareTo(totalAmount) < 0) {
            throw new BadRequestException(String.format(
                    "Insufficient payment: total is %s but paid %s",
                    totalAmount, amountPaid));
        }

        if (request.getPaymentMethod() != PaymentMethod.CASH
                && amountPaid.compareTo(totalAmount) != 0) {
            throw new BadRequestException(
                    "Amount paid must match total amount for " + request.getPaymentMethod());
        }

        BigDecimal changeAmount = amountPaid.subtract(totalAmount)
                .setScale(2, RoundingMode.HALF_UP);

        Bill bill = Bill.builder()
                .billNumber(generateBillNumber())
                .cashier(cashier)
                .customerName(trimToNull(request.getCustomerName()))
                .customerPhone(trimToNull(request.getCustomerPhone()))
                .subtotal(subtotal)
                .discountAmount(discountAmount)
                .taxRate(taxRate)
                .taxAmount(taxAmount)
                .totalAmount(totalAmount)
                .paymentMethod(request.getPaymentMethod())
                .amountPaid(amountPaid)
                .changeAmount(changeAmount)
                .status(BillStatus.COMPLETED)
                .build();

        billItems.forEach(bill::addItem);

        productRepository.saveAll(lockedProducts);
        Bill savedBill = billRepository.save(bill);

        evictProductCaches(lockedProducts);

        log.info("Created bill {} by cashier {} for total {}",
                savedBill.getBillNumber(), cashierEmail, savedBill.getTotalAmount());

        return mapToResponse(savedBill);
    }

    @Transactional(readOnly = true)
    public Page<BillResponse> getBills(
            Pageable pageable,
            String requesterEmail,
            boolean isAdmin) {

        Page<Bill> bills = isAdmin
                ? billRepository.findAllBy(pageable)
                : billRepository.findByCashierEmail(requesterEmail, pageable);

        return bills.map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public BillResponse getBillById(
            Long id,
            String requesterEmail,
            boolean isAdmin) {

        Bill bill = billRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bill not found"));
        enforceReadAccess(bill, requesterEmail, isAdmin);
        return mapToResponse(bill);
    }

    @Transactional(readOnly = true)
    public BillResponse getBillByNumber(
            String billNumber,
            String requesterEmail,
            boolean isAdmin) {

        Bill bill = billRepository.findWithDetailsByBillNumber(billNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Bill not found"));
        enforceReadAccess(bill, requesterEmail, isAdmin);
        return mapToResponse(bill);
    }

    @Transactional
    public BillResponse cancelBill(
            Long id,
            CancelBillRequest request,
            String adminEmail) {

        Bill bill = billRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bill not found"));

        if (bill.getStatus() == BillStatus.CANCELLED) {
            throw new IllegalStateException("Bill is already cancelled");
        }

        User admin = userRepository.findByEmail(adminEmail)
                .filter(user -> Boolean.TRUE.equals(user.getIsActive()))
                .orElseThrow(() -> new ResourceNotFoundException("Active admin not found"));

        Map<Long, Integer> quantitiesByProduct = new LinkedHashMap<>();
        for (BillItem item : bill.getItems()) {
            quantitiesByProduct.merge(item.getProduct().getId(), item.getQuantity(), Integer::sum);
        }

        List<Long> sortedIds = quantitiesByProduct.keySet().stream().sorted().toList();
        List<Product> lockedProducts = productRepository.findAllByIdInForUpdate(sortedIds);

        for (Product product : lockedProducts) {
            int restoredQty = quantitiesByProduct.getOrDefault(product.getId(), 0);
            product.setStockQuantity(product.getStockQuantity() + restoredQty);
        }

        bill.setStatus(BillStatus.CANCELLED);
        bill.setCancelledAt(Instant.now());
        bill.setCancelledBy(admin);
        bill.setCancellationReason(request.getReason().trim());

        productRepository.saveAll(lockedProducts);
        Bill updatedBill = billRepository.save(bill);

        evictProductCaches(lockedProducts);
        for (Product product : lockedProducts) {
            if (product.getStockQuantity() > product.getMinimumStockLevel()) {
                redisAlertService.removeAlert(product.getId());
            }
        }

        log.info("Cancelled bill {} by admin {}", updatedBill.getBillNumber(), adminEmail);
        return mapToResponse(updatedBill);
    }

    @Transactional(readOnly = true)
    public SalesSummaryResponse getSalesSummary(LocalDate fromDate, LocalDate toDate) {
        LocalDate effectiveFrom = fromDate != null ? fromDate : LocalDate.now(ZoneOffset.UTC);
        LocalDate effectiveTo = toDate != null ? toDate : effectiveFrom;

        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new BadRequestException("fromDate cannot be after toDate");
        }

        Instant start = effectiveFrom.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant end = effectiveTo.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        long completedCount = billRepository
                .countByStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                        BillStatus.COMPLETED, start, end);
        long cancelledCount = billRepository
                .countByStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                        BillStatus.CANCELLED, start, end);

        BigDecimal grossSales = zeroIfNull(
                billRepository.sumSubtotalByStatusAndPeriod(BillStatus.COMPLETED, start, end));
        BigDecimal totalDiscount = zeroIfNull(
                billRepository.sumDiscountByStatusAndPeriod(BillStatus.COMPLETED, start, end));
        BigDecimal totalTax = zeroIfNull(
                billRepository.sumTaxByStatusAndPeriod(BillStatus.COMPLETED, start, end));
        BigDecimal netRevenue = zeroIfNull(
                billRepository.sumTotalAmountByStatusAndPeriod(BillStatus.COMPLETED, start, end));
        BigDecimal grossItemProfit = zeroIfNull(
                billRepository.sumGrossItemProfitByStatusAndPeriod(BillStatus.COMPLETED, start, end));
        BigDecimal estimatedProfit = grossItemProfit.subtract(totalDiscount)
                .setScale(2, RoundingMode.HALF_UP);

        List<TopSellingProductResponse> topProducts = billRepository.findTopSellingProducts(
                BillStatus.COMPLETED, start, end, PageRequest.of(0, 5));

        return SalesSummaryResponse.builder()
                .fromDate(effectiveFrom)
                .toDate(effectiveTo)
                .completedBillsCount(completedCount)
                .cancelledBillsCount(cancelledCount)
                .grossSales(grossSales)
                .totalDiscount(totalDiscount)
                .totalTax(totalTax)
                .netRevenue(netRevenue)
                .estimatedProfit(estimatedProfit)
                .topSellingProducts(topProducts)
                .build();
    }

    private Map<Long, Integer> aggregateItemQuantities(List<BillItemRequest> items) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (BillItemRequest item : items) {
            quantities.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }
        return quantities;
    }

    private void evictProductCaches(List<Product> products) {
        for (Product product : products) {
            if (product.getBarcode() != null) {
                productCacheService.evictProduct(product.getBarcode());
            }
        }
    }

    private void enforceReadAccess(Bill bill, String requesterEmail, boolean isAdmin) {
        if (!isAdmin && !bill.getCashier().getEmail().equalsIgnoreCase(requesterEmail)) {
            throw new AccessDeniedException("You can only view bills you created");
        }
    }

    private String generateBillNumber() {
        String datePart = BILL_DATE_FORMAT.format(Instant.now());
        String randomPart = UUID.randomUUID().toString().replace("-", "")
                .substring(0, 8).toUpperCase();
        return "QB-" + datePart + "-" + randomPart;
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal zeroIfNull(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private BillResponse mapToResponse(Bill bill) {
        List<BillItemResponse> itemResponses = bill.getItems().stream()
                .map(item -> BillItemResponse.builder()
                        .id(item.getId())
                        .productId(item.getProduct().getId())
                        .productName(item.getProductName())
                        .productBarcode(item.getProductBarcode())
                        .unitPrice(item.getUnitPrice())
                        .quantity(item.getQuantity())
                        .lineTotal(item.getLineTotal())
                        .build())
                .toList();

        return BillResponse.builder()
                .id(bill.getId())
                .billNumber(bill.getBillNumber())
                .cashierId(bill.getCashier().getId())
                .cashierName(bill.getCashier().getFullName())
                .customerName(bill.getCustomerName())
                .customerPhone(bill.getCustomerPhone())
                .subtotal(bill.getSubtotal())
                .discountAmount(bill.getDiscountAmount())
                .taxRate(bill.getTaxRate())
                .taxAmount(bill.getTaxAmount())
                .totalAmount(bill.getTotalAmount())
                .paymentMethod(bill.getPaymentMethod())
                .amountPaid(bill.getAmountPaid())
                .changeAmount(bill.getChangeAmount())
                .status(bill.getStatus())
                .cancelledAt(bill.getCancelledAt())
                .cancelledByName(bill.getCancelledBy() != null
                        ? bill.getCancelledBy().getFullName()
                        : null)
                .cancellationReason(bill.getCancellationReason())
                .createdAt(bill.getCreatedAt())
                .items(itemResponses)
                .build();
    }
}

