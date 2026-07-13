package com.dms.dispatch.service;

import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * HTTP client for Driver Service.
 * Fetches available drivers to build candidate pool.
 */
@Component
@Slf4j
public class DriverServiceClient {

    private final WebClient webClient;

    public DriverServiceClient(@Value("${app.services.driver-url}") String driverBaseUrl) {
        this.webClient = WebClient.builder()
                .baseUrl(driverBaseUrl)
                .defaultHeader("Content-Type", "application/json")
                .build();
    }

    /**
     * Fetch available drivers from Driver Service for a given city.
     * Returns a list of DriverCandidate built from the response.
     */
    @SuppressWarnings("unchecked")
    public List<DriverCandidate> fetchAvailableDrivers(String city, String driverType) {
        try {
            String url = "/drivers/available" + (city != null ? "?city=" + city : "")
                    + (driverType != null ? "&driverType=" + driverType : "");

            Map<String, Object> response = webClient.get()
                    .uri(url)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();

            if (response == null || !Boolean.TRUE.equals(response.get("success"))) {
                log.warn("Driver Service returned no data for city={}", city);
                return List.of();
            }

            List<Map<String, Object>> data = (List<Map<String, Object>>) response.get("data");
            if (data == null) return List.of();

            List<DriverCandidate> candidates = new ArrayList<>();
            for (Map<String, Object> d : data) {
                try {
                    DriverCandidate c = DriverCandidate.builder()
                            .driverId(UUID.fromString((String) d.get("id")))
                            .driverCode((String) d.get("driverCode"))
                            .driverType((String) d.get("driverType"))
                            .vendorId(d.get("vendorId") != null ? UUID.fromString((String) d.get("vendorId")) : null)
                            .vehicleId(d.get("defaultVehicleId") != null ? UUID.fromString((String) d.get("defaultVehicleId")) : null)
                            .avgRating(parseDouble(d.get("avgRating"), 0.0))
                            .successRate(parseDouble(d.get("successRate"), 0.0))
                            .activeOrderCount(parseInt(d.get("activeOrderCount"), 0))
                            .totalDeliveries(parseInt(d.get("totalDeliveries"), 0))
                            .city((String) d.get("city"))
                            .build();
                    candidates.add(c);
                } catch (Exception e) {
                    log.warn("Skipping malformed driver entry: {}", e.getMessage());
                }
            }
            log.debug("Fetched {} available drivers from Driver Service for city={}", candidates.size(), city);
            return candidates;

        } catch (Exception e) {
            log.error("Failed to fetch available drivers: {}", e.getMessage());
            return List.of();
        }
    }

    private double parseDouble(Object v, double def) {
        if (v == null) return def;
        try { return Double.parseDouble(v.toString()); } catch (Exception e) { return def; }
    }

    private int parseInt(Object v, int def) {
        if (v == null) return def;
        try { return Integer.parseInt(v.toString()); } catch (Exception e) { return def; }
    }
}
