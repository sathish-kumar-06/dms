package com.dms.finance.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
public class GeneratePayoutRequest {
    @NotNull
    private UUID driverId;

    @NotNull
    private LocalDate periodFrom;

    @NotNull
    private LocalDate periodTo;
}
