package com.quickbill.billing.repository;

import com.quickbill.billing.dto.TopSellingProductResponse;
import com.quickbill.billing.entity.Bill;
import com.quickbill.billing.entity.BillStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BillRepository extends JpaRepository<Bill, Long> {

    @EntityGraph(attributePaths = {"items", "cashier", "cancelledBy"})
    Optional<Bill> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"items", "cashier", "cancelledBy"})
    Optional<Bill> findWithDetailsByBillNumber(String billNumber);

    @EntityGraph(attributePaths = {"cashier", "cancelledBy"})
    Page<Bill> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = {"cashier", "cancelledBy"})
    Page<Bill> findByCashierEmail(String email, Pageable pageable);

    long countByStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            BillStatus status, Instant start, Instant end);

    @Query("""
            SELECT SUM(b.subtotal)
            FROM Bill b
            WHERE b.status = :status
            AND b.createdAt >= :start
            AND b.createdAt < :end
            """)
    BigDecimal sumSubtotalByStatusAndPeriod(
            @Param("status") BillStatus status,
            @Param("start") Instant start,
            @Param("end") Instant end);

    @Query("""
            SELECT SUM(b.discountAmount)
            FROM Bill b
            WHERE b.status = :status
            AND b.createdAt >= :start
            AND b.createdAt < :end
            """)
    BigDecimal sumDiscountByStatusAndPeriod(
            @Param("status") BillStatus status,
            @Param("start") Instant start,
            @Param("end") Instant end);

    @Query("""
            SELECT SUM(b.taxAmount)
            FROM Bill b
            WHERE b.status = :status
            AND b.createdAt >= :start
            AND b.createdAt < :end
            """)
    BigDecimal sumTaxByStatusAndPeriod(
            @Param("status") BillStatus status,
            @Param("start") Instant start,
            @Param("end") Instant end);

    @Query("""
            SELECT SUM(b.totalAmount)
            FROM Bill b
            WHERE b.status = :status
            AND b.createdAt >= :start
            AND b.createdAt < :end
            """)
    BigDecimal sumTotalAmountByStatusAndPeriod(
            @Param("status") BillStatus status,
            @Param("start") Instant start,
            @Param("end") Instant end);

    @Query("""
            SELECT SUM((bi.unitPrice - bi.unitPurchasePrice) * bi.quantity)
            FROM BillItem bi
            WHERE bi.bill.status = :status
            AND bi.bill.createdAt >= :start
            AND bi.bill.createdAt < :end
            """)
    BigDecimal sumGrossItemProfitByStatusAndPeriod(
            @Param("status") BillStatus status,
            @Param("start") Instant start,
            @Param("end") Instant end);

    @Query("""
            SELECT new com.quickbill.billing.dto.TopSellingProductResponse(
                bi.product.id,
                bi.productName,
                SUM(bi.quantity),
                SUM(bi.lineTotal)
            )
            FROM BillItem bi
            WHERE bi.bill.status = :status
            AND bi.bill.createdAt >= :start
            AND bi.bill.createdAt < :end
            GROUP BY bi.product.id, bi.productName
            ORDER BY SUM(bi.quantity) DESC
            """)
    List<TopSellingProductResponse> findTopSellingProducts(
            @Param("status") BillStatus status,
            @Param("start") Instant start,
            @Param("end") Instant end,
            Pageable pageable);
}

