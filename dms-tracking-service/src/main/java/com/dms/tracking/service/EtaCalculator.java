package com.dms.tracking.service;

import com.dms.tracking.entity.OrderTrackingSnapshot;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Calculates ETA for an order based on:
 *   1. Haversine distance between driver's current position and destination
 *   2. Driver's current speed (if available), else configurable average
 *
 * Two-phase: before PICKED_UP the destination is the STORE; after it's the CUSTOMER.
 */
@Component
@Slf4j
public class EtaCalculator {

    @Value("${app.tracking.avg-speed-kmh:30}")
    private double avgSpeedKmh;

    /**
     * Compute ETA in minutes for this snapshot.
     * Returns null if insufficient data.
     */
    public EtaResult calculate(OrderTrackingSnapshot snap) {
        if (snap.getDriverLat() == null || snap.getDriverLon() == null) return null;

        double driverLat = snap.getDriverLat().doubleValue();
        double driverLon = snap.getDriverLon().doubleValue();

        // Before pickup → navigate to store; after pickup → navigate to customer
        boolean beforePickup = isBeforePickup(snap.getOrderStatus());

        double targetLat, targetLon;
        if (beforePickup && snap.getStoreLat() != null && snap.getStoreLon() != null) {
            targetLat = snap.getStoreLat().doubleValue();
            targetLon = snap.getStoreLon().doubleValue();
        } else if (snap.getDestLat() != null && snap.getDestLon() != null) {
            targetLat = snap.getDestLat().doubleValue();
            targetLon = snap.getDestLon().doubleValue();
        } else {
            return null;
        }

        double distanceKm = haversineKm(driverLat, driverLon, targetLat, targetLon);

        // Use driver's reported speed if reasonable; otherwise use urban average
        double speedKmh = avgSpeedKmh;
        if (snap.getDriverSpeedKmh() != null) {
            double reported = snap.getDriverSpeedKmh().doubleValue();
            if (reported >= 5.0 && reported <= 120.0) speedKmh = reported;
        }

        int etaMinutes = (int) Math.ceil(distanceKm / speedKmh * 60.0);
        // Floor at 1 minute, cap at 300 (data quality guard)
        etaMinutes = Math.max(1, Math.min(etaMinutes, 300));

        LocalDateTime estimatedArrival = LocalDateTime.now().plusMinutes(etaMinutes);

        return new EtaResult(etaMinutes, estimatedArrival, distanceKm, beforePickup);
    }

    private boolean isBeforePickup(String status) {
        return status == null ||
               status.equals("DRIVER_ASSIGNED") ||
               status.equals("DRIVER_ACCEPTED") ||
               status.equals("PICKUP_IN_PROGRESS");
    }

    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                 + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                 * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    public record EtaResult(int etaMinutes, LocalDateTime estimatedArrival,
                             double distanceKm, boolean navigatingToStore) {}
}
