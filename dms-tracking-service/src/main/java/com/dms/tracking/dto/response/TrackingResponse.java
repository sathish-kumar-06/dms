package com.dms.tracking.dto.response;

import com.dms.tracking.entity.OrderTrackingSnapshot;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data @Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TrackingResponse {

    private UUID   orderId;
    private String trackingCode;
    private String trackingUrl;

    private String orderStatus;
    private String statusDescription;

    // Driver
    private UUID   driverId;
    private String driverName;
    private String driverPhone;

    // Live location
    private BigDecimal driverLat;
    private BigDecimal driverLon;
    private BigDecimal driverSpeedKmh;
    private BigDecimal driverHeading;
    private LocalDateTime driverLocationAt;
    private Boolean locationIsStale;

    // Destination
    private BigDecimal destLat;
    private BigDecimal destLon;
    private String destAddress;

    // Store (for pickup phase)
    private BigDecimal storeLat;
    private BigDecimal storeLon;

    // ETA
    private Integer etaMinutes;
    private LocalDateTime estimatedArrival;
    private LocalDateTime etaUpdatedAt;

    // Milestones
    private LocalDateTime pickedUpAt;
    private LocalDateTime inTransitAt;
    private LocalDateTime nearDestinationAt;
    private LocalDateTime deliveredAt;

    private LocalDateTime updatedAt;

    public static TrackingResponse from(OrderTrackingSnapshot s, String publicUrl) {
        return TrackingResponse.builder()
                .orderId(s.getOrderId())
                .trackingCode(s.getTrackingCode())
                .trackingUrl(publicUrl + "/" + s.getTrackingCode())
                .orderStatus(s.getOrderStatus())
                .statusDescription(describeStatus(s.getOrderStatus()))
                .driverId(s.getDriverId())
                .driverName(s.getDriverName())
                .driverPhone(s.getDriverPhone())
                .driverLat(s.getDriverLat())
                .driverLon(s.getDriverLon())
                .driverSpeedKmh(s.getDriverSpeedKmh())
                .driverHeading(s.getDriverHeading())
                .driverLocationAt(s.getDriverLocationAt())
                .locationIsStale(s.isLocationStale(300))
                .destLat(s.getDestLat())
                .destLon(s.getDestLon())
                .destAddress(s.getDestAddress())
                .storeLat(s.getStoreLat())
                .storeLon(s.getStoreLon())
                .etaMinutes(s.getEtaMinutes())
                .estimatedArrival(s.getEstimatedArrival())
                .etaUpdatedAt(s.getEtaUpdatedAt())
                .pickedUpAt(s.getPickedUpAt())
                .inTransitAt(s.getInTransitAt())
                .nearDestinationAt(s.getNearDestinationAt())
                .deliveredAt(s.getDeliveredAt())
                .updatedAt(s.getUpdatedAt())
                .build();
    }

    private static String describeStatus(String s) {
        if (s == null) return null;
        return switch (s) {
            case "OMS_RECEIVED"      -> "Order Confirmed";
            case "PACKAGE_READY"     -> "Ready for Pickup";
            case "DRIVER_ASSIGNED"   -> "Driver Assigned";
            case "PICKUP_IN_PROGRESS"-> "Driver En Route to Store";
            case "PICKED_UP"         -> "Picked Up";
            case "IN_TRANSIT"        -> "On the Way";
            case "NEAR_DESTINATION"  -> "Almost There!";
            case "DELIVERED"         -> "Delivered";
            case "DELIVERY_FAILED"   -> "Delivery Failed";
            case "CANCELLED"         -> "Cancelled";
            case "RETURNED_TO_STORE" -> "Returned to Store";
            default -> s;
        };
    }
}
