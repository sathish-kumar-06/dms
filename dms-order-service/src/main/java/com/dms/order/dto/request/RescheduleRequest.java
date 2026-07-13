package com.dms.order.dto.request;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class RescheduleRequest {

    @NotNull(message = "New delivery time is required")
    @Future(message = "Scheduled time must be in the future")
    private LocalDateTime scheduledDeliveryAt;

    private LocalDateTime deliveryWindowStart;
    private LocalDateTime deliveryWindowEnd;
    private String reason;
}
