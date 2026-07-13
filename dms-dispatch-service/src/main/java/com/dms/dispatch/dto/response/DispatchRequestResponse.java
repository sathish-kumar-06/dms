package com.dms.dispatch.dto.response;

import com.dms.dispatch.entity.DispatchOffer;
import com.dms.dispatch.entity.DispatchRequest;
import com.dms.dispatch.enums.*;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Data @Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DispatchRequestResponse {

    private UUID id;
    private UUID orderId;
    private String orderTrackingCode;
    private String storeCode;
    private String city;

    private OrderType orderType;
    private Priority priority;
    private DispatchMethod dispatchMethod;
    private Boolean isFragile;
    private Boolean requiresRefrigeration;

    private UUID assignedDriverId;
    private String assignedDriverCode;
    private UUID assignedVendorId;

    private DispatchStatus status;
    private Integer attemptCount;
    private Integer maxAttempts;
    private String failureReason;

    private LocalDateTime requestedAt;
    private LocalDateTime dispatchedAt;
    private LocalDateTime acceptedAt;
    private LocalDateTime timeoutAt;
    private LocalDateTime completedAt;

    private List<OfferSummary> offers;

    @Data @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class OfferSummary {
        private UUID id;
        private UUID driverId;
        private String driverCode;
        private BigDecimal driverScore;
        private OfferStatus status;
        private LocalDateTime offeredAt;
        private LocalDateTime expiresAt;
        private String rejectionReason;

        public static OfferSummary from(DispatchOffer o) {
            return OfferSummary.builder()
                    .id(o.getId())
                    .driverId(o.getDriverId())
                    .driverCode(o.getDriverCode())
                    .driverScore(o.getDriverScore())
                    .status(o.getStatus())
                    .offeredAt(o.getOfferedAt())
                    .expiresAt(o.getExpiresAt())
                    .rejectionReason(o.getRejectionReason())
                    .build();
        }
    }

    public static DispatchRequestResponse from(DispatchRequest r) {
        return DispatchRequestResponse.builder()
                .id(r.getId())
                .orderId(r.getOrderId())
                .orderTrackingCode(r.getOrderTrackingCode())
                .storeCode(r.getStoreCode())
                .city(r.getCity())
                .orderType(r.getOrderType())
                .priority(r.getPriority())
                .dispatchMethod(r.getDispatchMethod())
                .isFragile(r.getIsFragile())
                .requiresRefrigeration(r.getRequiresRefrigeration())
                .assignedDriverId(r.getAssignedDriverId())
                .assignedDriverCode(r.getAssignedDriverCode())
                .assignedVendorId(r.getAssignedVendorId())
                .status(r.getStatus())
                .attemptCount(r.getAttemptCount())
                .maxAttempts(r.getMaxAttempts())
                .failureReason(r.getFailureReason())
                .requestedAt(r.getRequestedAt())
                .dispatchedAt(r.getDispatchedAt())
                .acceptedAt(r.getAcceptedAt())
                .timeoutAt(r.getTimeoutAt())
                .completedAt(r.getCompletedAt())
                .offers(r.getOffers() != null
                        ? r.getOffers().stream().map(OfferSummary::from).collect(Collectors.toList())
                        : List.of())
                .build();
    }
}
