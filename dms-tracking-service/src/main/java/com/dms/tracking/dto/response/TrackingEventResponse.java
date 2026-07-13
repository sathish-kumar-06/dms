package com.dms.tracking.dto.response;

import com.dms.tracking.entity.TrackingEvent;
import com.dms.tracking.enums.TrackingEventType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data @Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TrackingEventResponse {
    private UUID id;
    private TrackingEventType eventType;
    private String orderStatus;
    private String description;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private Integer etaMinutes;
    private LocalDateTime estimatedArrival;
    private LocalDateTime occurredAt;

    public static TrackingEventResponse from(TrackingEvent e) {
        return TrackingEventResponse.builder()
                .id(e.getId()).eventType(e.getEventType()).orderStatus(e.getOrderStatus())
                .description(e.getDescription()).latitude(e.getLatitude()).longitude(e.getLongitude())
                .etaMinutes(e.getEtaMinutes()).estimatedArrival(e.getEstimatedArrival())
                .occurredAt(e.getOccurredAt()).build();
    }
}
