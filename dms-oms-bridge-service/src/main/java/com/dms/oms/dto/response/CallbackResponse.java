package com.dms.oms.dto.response;

import com.dms.oms.enums.OrderStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class CallbackResponse {
    private UUID id;
    private String omsOrderId;
    private UUID dmsOrderId;
    private OrderStatus status;
    private Integer attemptCount;
    private Integer maxAttempts;
    private Boolean isDelivered;
    private Integer httpStatusCode;
    private LocalDateTime nextRetryAt;
    private LocalDateTime deliveredAt;
    private LocalDateTime createdAt;
}
