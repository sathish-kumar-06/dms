package com.dms.finance.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MarkPaidRequest {
    @NotBlank
    private String paymentRef;

    private String notes;
}
