package com.dms.order.dto.request;

import com.dms.order.enums.DispatchMethod;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class AssignDriverRequest {

    @NotNull(message = "Driver ID is required")
    private UUID driverId;

    @NotBlank(message = "Driver type is required")
    private String driverType;   // OWN_DRIVER | VENDOR_DRIVER

    private UUID vendorId;
    private UUID vehicleId;

    private DispatchMethod dispatchMethod = DispatchMethod.AUTO;
}
