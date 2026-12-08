package com.quickbill.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SalesSummaryResponse {

    private LocalDate fromDate;

    private LocalDate toDate;

    private long completedBillsCount;

    private long cancelledBillsCount;

    private BigDecimal grossSales;

    private BigDecimal totalDiscount;

    private BigDecimal totalTax;

    private BigDecimal netRevenue;

    private BigDecimal estimatedProfit;

    private List<TopSellingProductResponse> topSellingProducts;
}

