package com.quickbill.billing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CancelBillRequest {

    @NotBlank(message = "Cancellation reason is required")
    @Size(max = 300, message = "Cancellation reason cannot exceed 300 characters")
    private String reason;
}

