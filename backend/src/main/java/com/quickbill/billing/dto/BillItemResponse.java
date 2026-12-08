package com.quickbill.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillItemResponse {

    private Long id;

    private Long productId;

    private String productName;

    private String productBarcode;

    private BigDecimal unitPrice;

    private Integer quantity;

    private BigDecimal lineTotal;
}

