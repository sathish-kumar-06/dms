package com.dms.finance.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class CodCollectionRequest {
    @NotNull @DecimalMin("0.00") private BigDecimal amountCollected;
    private String collectedBy;
    private String notes;
}
