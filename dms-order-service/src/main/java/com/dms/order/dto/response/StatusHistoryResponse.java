package com.dms.order.dto.response;

import com.dms.order.entity.OrderStatusHistory;
import com.dms.order.enums.OrderStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data @Builder
public class StatusHistoryResponse {

    private UUID id;
    private OrderStatus status;
    private OrderStatus previousStatus;
    private String changedByRole;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String notes;
    private Boolean omsNotified;
    private LocalDateTime createdAt;

    public static StatusHistoryResponse from(OrderStatusHistory h) {
        return StatusHistoryResponse.builder()
                .id(h.getId())
                .status(h.getStatus())
                .previousStatus(h.getPreviousStatus())
                .changedByRole(h.getChangedByRole())
                .latitude(h.getLatitude())
                .longitude(h.getLongitude())
                .notes(h.getNotes())
                .omsNotified(h.getOmsNotified())
                .createdAt(h.getCreatedAt())
                .build();
    }
}
