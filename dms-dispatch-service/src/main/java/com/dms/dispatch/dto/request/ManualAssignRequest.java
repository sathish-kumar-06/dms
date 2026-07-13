package com.dms.dispatch.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.UUID;

@Data
public class ManualAssignRequest {
    @NotNull(message = "Driver ID is required")
    private UUID driverId;
    private String driverCode;
    private UUID vendorId;
    private String notes;
}
