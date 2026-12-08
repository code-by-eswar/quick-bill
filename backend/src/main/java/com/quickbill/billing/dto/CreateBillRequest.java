package com.quickbill.billing.dto;

import com.quickbill.billing.entity.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class CreateBillRequest {

    @Size(max = 150, message = "Customer name cannot exceed 150 characters")
    private String customerName;

    @Pattern(regexp = "^$|^[0-9]{10,15}$",
            message = "Customer phone must contain 10 to 15 digits")
    private String customerPhone;

    @DecimalMin(value = "0.00", message = "Discount amount cannot be negative")
    private BigDecimal discountAmount;

    @DecimalMin(value = "0.00", message = "Tax rate cannot be negative")
    @DecimalMax(value = "100.00", message = "Tax rate cannot exceed 100")
    private BigDecimal taxRate;

    @NotNull(message = "Payment method is required")
    private PaymentMethod paymentMethod;

    @NotNull(message = "Amount paid is required")
    @DecimalMin(value = "0.00", inclusive = false,
            message = "Amount paid must be greater than zero")
    private BigDecimal amountPaid;

    @NotEmpty(message = "At least one item is required")
    @Valid
    private List<BillItemRequest> items;
}

