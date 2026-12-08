package com.quickbill.billing.dto;

import com.quickbill.billing.entity.BillStatus;
import com.quickbill.billing.entity.PaymentMethod;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillResponse {

    private Long id;

    private String billNumber;

    private Long cashierId;

    private String cashierName;

    private String customerName;

    private String customerPhone;

    private BigDecimal subtotal;

    private BigDecimal discountAmount;

    private BigDecimal taxRate;

    private BigDecimal taxAmount;

    private BigDecimal totalAmount;

    private PaymentMethod paymentMethod;

    private BigDecimal amountPaid;

    private BigDecimal changeAmount;

    private BillStatus status;

    private Instant cancelledAt;

    private String cancelledByName;

    private String cancellationReason;

    private Instant createdAt;

    private List<BillItemResponse> items;
}

