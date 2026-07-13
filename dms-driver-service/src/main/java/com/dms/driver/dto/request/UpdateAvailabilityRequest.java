package com.dms.driver.dto.request;

import com.dms.driver.enums.AvailabilityStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateAvailabilityRequest {
    @NotNull
    private AvailabilityStatus status;
    private String reason;
}
