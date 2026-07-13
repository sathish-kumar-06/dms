package com.dms.dispatch.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.UUID;

@Data
public class DriverOfferResponseRequest {
    @NotNull
    private UUID driverId;
    @NotNull
    private Boolean accepted;
    private String rejectionReason;
}
