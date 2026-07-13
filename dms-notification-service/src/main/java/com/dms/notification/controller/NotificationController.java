package com.dms.notification.controller;

import com.dms.notification.dto.request.*;
import com.dms.notification.dto.response.*;
import com.dms.notification.enums.*;
import com.dms.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Send, query, and manage notification preferences")
@SecurityRequirement(name = "Bearer")
public class NotificationController {

    private final NotificationService notificationService;

    // ── Admin: search notification logs ──────────────────────────

    @GetMapping("/notifications")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Search notification logs")
    public ResponseEntity<ApiResponse<List<NotificationLogResponse>>> search(
            @RequestParam(required = false) NotificationStatus status,
            @RequestParam(required = false) NotificationChannel channel,
            @RequestParam(required = false) UUID orderId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.paged(
                notificationService.search(status, channel, orderId, from, PageRequest.of(page, size))));
    }

    @GetMapping("/notifications/orders/{orderId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DISPATCHER')")
    @Operation(summary = "Get all notifications sent for a specific order")
    public ResponseEntity<ApiResponse<List<NotificationLogResponse>>> getByOrder(@PathVariable UUID orderId) {
        return ResponseEntity.ok(ApiResponse.ok(notificationService.getByOrderId(orderId)));
    }

    // ── Admin: manual send ────────────────────────────────────────

    @PostMapping("/notifications/send")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Manually send a notification (admin use)")
    public ResponseEntity<ApiResponse<NotificationLogResponse>> sendManual(
            @Valid @RequestBody ManualNotificationRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(notificationService.sendManual(req)));
    }

    // ── Admin: trigger retry ──────────────────────────────────────

    @PostMapping("/notifications/retry")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Trigger immediate retry of all due failed notifications")
    public ResponseEntity<ApiResponse<Void>> retryFailed() {
        int retried = notificationService.retryFailed();
        return ResponseEntity.ok(ApiResponse.message("Retried " + retried + " notifications"));
    }

    // ── Preferences (self-service) ────────────────────────────────

    @PutMapping("/notifications/preferences")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Update own notification preferences (channel opt-in/out, FCM token, language)")
    public ResponseEntity<ApiResponse<Void>> updatePreferences(
            @RequestBody UpdatePreferencesRequest req,
            Authentication auth
    ) {
        UUID recipientId = UUID.fromString((String) auth.getPrincipal());
        Map<String, Object> updates = new LinkedHashMap<>();
        if (req.getSmsEnabled()    != null) updates.put("smsEnabled",    req.getSmsEnabled());
        if (req.getEmailEnabled()  != null) updates.put("emailEnabled",  req.getEmailEnabled());
        if (req.getPushEnabled()   != null) updates.put("pushEnabled",   req.getPushEnabled());
        if (req.getOrderUpdates()  != null) updates.put("orderUpdates",  req.getOrderUpdates());
        if (req.getEtaUpdates()    != null) updates.put("etaUpdates",    req.getEtaUpdates());
        if (req.getPhone()         != null) updates.put("phone",         req.getPhone());
        if (req.getEmail()         != null) updates.put("email",         req.getEmail());
        if (req.getFcmToken()      != null) updates.put("fcmToken",      req.getFcmToken());
        if (req.getLanguage()      != null) updates.put("language",      req.getLanguage());

        notificationService.upsertPreferences(recipientId, RecipientType.CUSTOMER, updates);
        return ResponseEntity.ok(ApiResponse.message("Preferences updated"));
    }

    // ── Driver: register FCM token ────────────────────────────────

    @PutMapping("/notifications/driver/fcm-token")
    @PreAuthorize("hasAnyRole('DRIVER','SUPER_ADMIN','ADMIN')")
    @Operation(summary = "Register or refresh driver FCM token for push notifications")
    public ResponseEntity<ApiResponse<Void>> registerDriverFcmToken(
            @RequestBody Map<String, String> body,
            Authentication auth
    ) {
        UUID driverId = UUID.fromString((String) auth.getPrincipal());
        String token = body.get("fcmToken");
        if (token == null || token.isBlank()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("INVALID", "fcmToken is required"));
        }
        notificationService.upsertPreferences(driverId, RecipientType.DRIVER,
                Map.of("fcmToken", token, "pushEnabled", true));
        return ResponseEntity.ok(ApiResponse.message("FCM token registered"));
    }
}
