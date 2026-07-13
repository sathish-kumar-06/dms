package com.dms.order.dto.request;

import com.dms.order.enums.OrderStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class UpdateStatusRequest {

    @NotNull(message = "Status is required")
    private OrderStatus status;

    private String notes;
    private String failureReason;

    // GPS at time of status change (from driver app)
    private BigDecimal latitude;
    private BigDecimal longitude;
}
