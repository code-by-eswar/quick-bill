package com.quickbill.billing.service;

import com.quickbill.billing.dto.BillItemRequest;
import com.quickbill.billing.dto.BillResponse;
import com.quickbill.billing.dto.CancelBillRequest;
import com.quickbill.billing.dto.CreateBillRequest;
import com.quickbill.billing.entity.Bill;
import com.quickbill.billing.entity.BillItem;
import com.quickbill.billing.entity.BillStatus;
import com.quickbill.billing.entity.PaymentMethod;
import com.quickbill.billing.repository.BillRepository;
import com.quickbill.cache.ProductCacheService;
import com.quickbill.exception.BadRequestException;
import com.quickbill.exception.InsufficientStockException;
import com.quickbill.notification.RedisAlertService;
import com.quickbill.product.entity.Product;
import com.quickbill.product.repository.ProductRepository;
import com.quickbill.user.entity.Role;
import com.quickbill.user.entity.User;
import com.quickbill.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillServiceTest {

    @Mock
    private BillRepository billRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProductCacheService productCacheService;

    @Mock
    private RedisAlertService redisAlertService;

    @InjectMocks
    private BillService billService;

    @Test
    void createBill_mergesDuplicateItemsComputesTotalsDeductsStockAndEvictsCache() {
        User cashier = User.builder()
                .id(1L).fullName("Cashier").email("cashier@quickbill.com")
                .role(Role.CASHIER).isActive(true).build();

        Product p1 = Product.builder()
                .id(10L).name("Notebook").barcode("NB-10")
                .purchasePrice(new BigDecimal("30.00"))
                .sellingPrice(new BigDecimal("50.00"))
                .stockQuantity(10).minimumStockLevel(2).isActive(true).build();

        Product p2 = Product.builder()
                .id(20L).name("Pen").barcode("PEN-20")
                .purchasePrice(new BigDecimal("5.00"))
                .sellingPrice(new BigDecimal("10.00"))
                .stockQuantity(20).minimumStockLevel(5).isActive(true).build();

        CreateBillRequest request = new CreateBillRequest();
        request.setPaymentMethod(PaymentMethod.CASH);
        request.setDiscountAmount(new BigDecimal("10.00"));
        request.setTaxRate(new BigDecimal("18.00"));
        request.setAmountPaid(new BigDecimal("150.00"));
        request.setItems(List.of(
                itemReq(20L, 1),
                itemReq(10L, 2),
                itemReq(20L, 1) // duplicate product id -> total 2 pens
        ));

        when(userRepository.findByEmail("cashier@quickbill.com")).thenReturn(Optional.of(cashier));
        when(productRepository.findAllByIdInForUpdate(List.of(10L, 20L))).thenReturn(List.of(p1, p2));
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> {
            Bill bill = inv.getArgument(0);
            bill.setId(100L);
            return bill;
        });

        BillResponse response = billService.createBill(request, "cashier@quickbill.com");

        // Subtotal = 2*50 + 2*10 = 120.00; discount = 10.00; taxable = 110.00; tax 18% = 19.80; total = 129.80
        assertEquals(new BigDecimal("120.00"), response.getSubtotal());
        assertEquals(new BigDecimal("19.80"), response.getTaxAmount());
        assertEquals(new BigDecimal("129.80"), response.getTotalAmount());
        assertEquals(new BigDecimal("20.20"), response.getChangeAmount());
        assertEquals(BillStatus.COMPLETED, response.getStatus());
        assertEquals(8, p1.getStockQuantity());
        assertEquals(18, p2.getStockQuantity());
        verify(productCacheService).evictProduct("NB-10");
        verify(productCacheService).evictProduct("PEN-20");
    }

    @Test
    void createBill_insufficientStock_throwsConflictWithoutSaving() {
        User cashier = User.builder()
                .id(1L).email("cashier@quickbill.com").role(Role.CASHIER).isActive(true).build();
        Product p1 = Product.builder()
                .id(10L).name("Notebook").sellingPrice(new BigDecimal("50.00"))
                .purchasePrice(new BigDecimal("30.00"))
                .stockQuantity(1).minimumStockLevel(2).isActive(true).build();

        CreateBillRequest request = new CreateBillRequest();
        request.setPaymentMethod(PaymentMethod.CASH);
        request.setAmountPaid(new BigDecimal("100.00"));
        request.setItems(List.of(itemReq(10L, 2)));

        when(userRepository.findByEmail("cashier@quickbill.com")).thenReturn(Optional.of(cashier));
        when(productRepository.findAllByIdInForUpdate(List.of(10L))).thenReturn(List.of(p1));

        assertThrows(InsufficientStockException.class,
                () -> billService.createBill(request, "cashier@quickbill.com"));
        verify(billRepository, never()).save(any());
    }

    @Test
    void createBill_cardOverpayment_throwsBadRequest() {
        User cashier = User.builder()
                .id(1L).email("cashier@quickbill.com").role(Role.CASHIER).isActive(true).build();
        Product p1 = Product.builder()
                .id(10L).name("Notebook").sellingPrice(new BigDecimal("50.00"))
                .purchasePrice(new BigDecimal("30.00"))
                .stockQuantity(5).minimumStockLevel(2).isActive(true).build();

        CreateBillRequest request = new CreateBillRequest();
        request.setPaymentMethod(PaymentMethod.UPI);
        request.setAmountPaid(new BigDecimal("100.00")); // total is 50.00
        request.setItems(List.of(itemReq(10L, 1)));

        when(userRepository.findByEmail("cashier@quickbill.com")).thenReturn(Optional.of(cashier));
        when(productRepository.findAllByIdInForUpdate(List.of(10L))).thenReturn(List.of(p1));

        assertThrows(BadRequestException.class,
                () -> billService.createBill(request, "cashier@quickbill.com"));
        verify(billRepository, never()).save(any());
    }

    @Test
    void cancelBill_restoresStockEvictsCacheAndClearsAlert() {
        User admin = User.builder()
                .id(1L).fullName("Admin").email("admin@quickbill.com")
                .role(Role.ADMIN).isActive(true).build();
        Product product = Product.builder()
                .id(10L).name("Notebook").barcode("NB-10")
                .stockQuantity(3).minimumStockLevel(5).isActive(true).build();

        Bill bill = Bill.builder()
                .id(55L)
                .billNumber("QB-20261207-AABBCCDD")
                .cashier(admin)
                .status(BillStatus.COMPLETED)
                .subtotal(new BigDecimal("200.00"))
                .discountAmount(BigDecimal.ZERO)
                .taxRate(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("200.00"))
                .paymentMethod(PaymentMethod.CASH)
                .amountPaid(new BigDecimal("200.00"))
                .changeAmount(BigDecimal.ZERO)
                .build();
        bill.addItem(BillItem.builder()
                .id(1L).product(product).productName("Notebook")
                .unitPrice(new BigDecimal("50.00"))
                .unitPurchasePrice(new BigDecimal("30.00"))
                .quantity(4).lineTotal(new BigDecimal("200.00")).build());

        CancelBillRequest cancelReq = new CancelBillRequest();
        cancelReq.setReason("Customer returned items");

        when(billRepository.findWithDetailsById(55L)).thenReturn(Optional.of(bill));
        when(userRepository.findByEmail("admin@quickbill.com")).thenReturn(Optional.of(admin));
        when(productRepository.findAllByIdInForUpdate(List.of(10L))).thenReturn(List.of(product));
        when(billRepository.save(any(Bill.class))).thenAnswer(inv -> inv.getArgument(0));

        BillResponse response = billService.cancelBill(55L, cancelReq, "admin@quickbill.com");

        assertEquals(BillStatus.CANCELLED, response.getStatus());
        assertEquals(7, product.getStockQuantity()); // 3 + 4 restored (> 5 minStockLevel)
        verify(productCacheService).evictProduct("NB-10");
        verify(redisAlertService).removeAlert(10L);
    }

    private BillItemRequest itemReq(Long productId, int qty) {
        BillItemRequest item = new BillItemRequest();
        item.setProductId(productId);
        item.setQuantity(qty);
        return item;
    }
}

