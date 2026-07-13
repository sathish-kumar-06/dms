package com.dms.tracking.controller;

import com.dms.tracking.dto.response.*;
import com.dms.tracking.service.TrackingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
@Tag(name = "Tracking", description = "Real-time order tracking")
public class TrackingController {

    private final TrackingService trackingService;

    // ── Public (no auth) — customer tracking page ─────────────────

    @GetMapping("/public/track/{trackingCode}")
    @Operation(summary = "Public tracking by code — no authentication required")
    public ResponseEntity<ApiResponse<TrackingResponse>> publicTrack(
            @PathVariable String trackingCode) {
        return ResponseEntity.ok(ApiResponse.ok(trackingService.getByTrackingCode(trackingCode)));
    }

    // ── Authenticated ─────────────────────────────────────────────

    @GetMapping("/tracking/orders/{orderId}")
    @PreAuthorize("isAuthenticated()")
    @SecurityRequirement(name = "Bearer")
    @Operation(summary = "Get tracking snapshot by order ID")
    public ResponseEntity<ApiResponse<TrackingResponse>> getByOrderId(
            @PathVariable UUID orderId) {
        return ResponseEntity.ok(ApiResponse.ok(trackingService.getByOrderId(orderId)));
    }

    @GetMapping("/tracking/code/{trackingCode}")
    @PreAuthorize("isAuthenticated()")
    @SecurityRequirement(name = "Bearer")
    @Operation(summary = "Get tracking snapshot by tracking code (authenticated)")
    public ResponseEntity<ApiResponse<TrackingResponse>> getByCode(
            @PathVariable String trackingCode) {
        return ResponseEntity.ok(ApiResponse.ok(trackingService.getByTrackingCode(trackingCode)));
    }

    @GetMapping("/tracking/orders/{orderId}/timeline")
    @PreAuthorize("isAuthenticated()")
    @SecurityRequirement(name = "Bearer")
    @Operation(summary = "Customer-facing event timeline (status changes + milestones only)")
    public ResponseEntity<ApiResponse<List<TrackingEventResponse>>> getTimeline(
            @PathVariable UUID orderId) {
        List<TrackingEventResponse> timeline = trackingService.getTimeline(orderId)
                .stream().map(TrackingEventResponse::from).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.ok(timeline));
    }

    @GetMapping("/tracking/orders/{orderId}/route")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    @SecurityRequirement(name = "Bearer")
    @Operation(summary = "Last N GPS pings for route polyline rendering (admin/dispatcher)")
    public ResponseEntity<ApiResponse<List<TrackingEventResponse>>> getRoutePings(
            @PathVariable UUID orderId,
            @RequestParam(defaultValue = "100") int limit) {
        List<TrackingEventResponse> pings = trackingService.getRoutePings(orderId, Math.min(limit, 500))
                .stream().map(TrackingEventResponse::from).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.ok(pings));
    }
}
