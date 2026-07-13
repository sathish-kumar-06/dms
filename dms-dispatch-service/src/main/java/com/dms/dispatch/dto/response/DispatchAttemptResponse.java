package com.dms.dispatch.dto.response;

import com.dms.dispatch.entity.DispatchAttempt;
import com.dms.dispatch.entity.DispatchOffer;
import com.dms.dispatch.enums.DispatchMethod;
import com.dms.dispatch.enums.DispatchStatus;
import com.dms.dispatch.enums.OfferStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Data @Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DispatchAttemptResponse {

    private UUID id;
    private UUID orderId;
    private String trackingCode;
    private String storeCode;
    private String city;
    private String orderType;
    private String priority;
    private DispatchMethod dispatchMethod;
    private DispatchStatus status;

    private UUID assignedDriverId;
    private LocalDateTime assignedAt;

    private Integer attemptNumber;
    private Integer totalOffersSent;
    private Integer roundsCompleted;
    private String failureReason;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime completedAt;

    private List<OfferSummary> offers;

    @Data @Builder
    public static class OfferSummary {
        private UUID id;
        private UUID driverId;
        private String driverCode;
        private Integer offerRound;
        private BigDecimal distanceKm;
        private Integer etaMinutes;
        private OfferStatus status;
        private LocalDateTime sentAt;
        private LocalDateTime respondedAt;

        public static OfferSummary from(DispatchOffer o) {
            return OfferSummary.builder()
                    .id(o.getId()).driverId(o.getDriverId()).driverCode(o.getDriverCode())
                    .offerRound(o.getOfferRound()).distanceKm(o.getDistanceKm())
                    .etaMinutes(o.getEtaMinutes()).status(o.getStatus())
                    .sentAt(o.getSentAt()).respondedAt(o.getRespondedAt())
                    .build();
        }
    }

    public static DispatchAttemptResponse from(DispatchAttempt a) {
        return DispatchAttemptResponse.builder()
                .id(a.getId()).orderId(a.getOrderId()).trackingCode(a.getTrackingCode())
                .storeCode(a.getStoreCode()).city(a.getCity())
                .orderType(a.getOrderType()).priority(a.getPriority())
                .dispatchMethod(a.getDispatchMethod()).status(a.getStatus())
                .assignedDriverId(a.getAssignedDriverId()).assignedAt(a.getAssignedAt())
                .attemptNumber(a.getAttemptNumber()).totalOffersSent(a.getTotalOffersSent())
                .roundsCompleted(a.getRoundsCompleted()).failureReason(a.getFailureReason())
                .createdAt(a.getCreatedAt()).updatedAt(a.getUpdatedAt()).completedAt(a.getCompletedAt())
                .offers(a.getOffers() != null
                        ? a.getOffers().stream().map(OfferSummary::from).collect(Collectors.toList())
                        : List.of())
                .build();
    }
}
