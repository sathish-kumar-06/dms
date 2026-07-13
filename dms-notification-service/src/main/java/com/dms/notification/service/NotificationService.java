package com.dms.notification.service;

import com.dms.notification.dto.request.ManualNotificationRequest;
import com.dms.notification.dto.response.NotificationLogResponse;
import com.dms.notification.entity.*;
import com.dms.notification.enums.*;
import com.dms.notification.repository.*;
import com.dms.notification.service.channel.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationLogRepository       logRepository;
    private final NotificationPreferenceRepository prefRepository;
    private final NotificationTemplateEngine       templateEngine;
    private final ApplicationContext               ctx;   // used to resolve channel providers by name

    @Value("${app.notification.max-retries:3}")
    private int maxRetries;

    @Value("${app.notification.retry-delay-seconds:30}")
    private int retryDelaySeconds;

    @Value("${app.notification.dedup-window-seconds:60}")
    private int dedupWindowSeconds;

    // ── Order status change → notify customer ─────────────────────

    @Transactional
    public void notifyOrderStatusChanged(Map<String, Object> event) {
        String status      = str(event, "status");
        String orderIdStr  = str(event, "orderId");
        String code        = str(event, "trackingCode");
        String phone       = str(event, "customerPhone");
        String email       = str(event, "customerEmail");
        String recipIdStr  = str(event, "customerId");
        String etaMinutes  = str(event, "etaMinutes");

        String templateKey = NotificationTemplateEngine.templateKeyForStatus(status);
        if (templateKey == null) return;  // internal status — no customer notification

        UUID orderId    = parseUuid(orderIdStr);
        UUID recipientId = parseUuid(recipIdStr);

        // Load preferences (language, channel opt-ins)
        NotificationPreference prefs = recipientId != null
                ? prefRepository.findByRecipientIdAndRecipientType(recipientId, RecipientType.CUSTOMER)
                    .orElse(defaultPrefs(recipientId, phone, email))
                : defaultPrefs(null, phone, email);

        if (!prefs.getOrderUpdates()) return;

        Map<String, String> vars = Map.of(
            "trackingCode", code != null ? code : "",
            "trackingUrl",  "https://track.dms.com/" + (code != null ? code : ""),
            "etaMinutes",   etaMinutes != null ? etaMinutes : "—",
            "status",       status
        );

        // SMS
        if (prefs.getSmsEnabled() && phone != null) {
            dispatch(orderId, code, status, TriggerType.ORDER_STATUS_CHANGED,
                    RecipientType.CUSTOMER, recipientId, phone, null, null,
                    NotificationChannel.SMS, templateKey, prefs.getLanguage(), vars);
        }
        // Push
        if (prefs.getPushEnabled() && prefs.getFcmToken() != null) {
            dispatch(orderId, code, status, TriggerType.ORDER_STATUS_CHANGED,
                    RecipientType.CUSTOMER, recipientId, null, null, prefs.getFcmToken(),
                    NotificationChannel.PUSH, templateKey, prefs.getLanguage(), vars);
        }
        // Email (only for key milestones)
        if (prefs.getEmailEnabled() && email != null && isMilestoneStatus(status)) {
            dispatch(orderId, code, status, TriggerType.ORDER_STATUS_CHANGED,
                    RecipientType.CUSTOMER, recipientId, null, email, null,
                    NotificationChannel.EMAIL, templateKey, prefs.getLanguage(), vars);
        }
    }

    // ── Driver offer push ─────────────────────────────────────────

    @Transactional
    public void notifyDriverOffer(Map<String, Object> event) {
        String driverIdStr = str(event, "driverId");
        String orderIdStr  = str(event, "orderId");
        String code        = str(event, "trackingCode");
        String city        = str(event, "city");
        String distanceKm  = str(event, "distanceKm");
        String expiresAt   = str(event, "expiresAt");

        UUID driverId = parseUuid(driverIdStr);
        if (driverId == null) return;

        NotificationPreference prefs = prefRepository
                .findByRecipientIdAndRecipientType(driverId, RecipientType.DRIVER)
                .orElse(defaultPrefs(driverId, null, null));

        String expiresInMinutes = "2";  // default
        try {
            if (expiresAt != null) {
                long mins = java.time.temporal.ChronoUnit.MINUTES.between(
                        LocalDateTime.now(), LocalDateTime.parse(expiresAt));
                expiresInMinutes = String.valueOf(Math.max(1, mins));
            }
        } catch (Exception ignored) {}

        Map<String, String> vars = Map.of(
            "trackingCode",      code != null ? code : "",
            "city",              city != null ? city : "",
            "distanceKm",        distanceKm != null ? distanceKm : "?",
            "expiresInMinutes",  expiresInMinutes
        );

        if (prefs.getPushEnabled() && prefs.getFcmToken() != null) {
            dispatch(parseUuid(orderIdStr), code, null, TriggerType.DRIVER_OFFER,
                    RecipientType.DRIVER, driverId, null, null, prefs.getFcmToken(),
                    NotificationChannel.PUSH, "DRIVER_OFFER", prefs.getLanguage(), vars);
        }
        // Also SMS the driver if no FCM token
        if (prefs.getSmsEnabled() && prefs.getPhone() != null && prefs.getFcmToken() == null) {
            dispatch(parseUuid(orderIdStr), code, null, TriggerType.DRIVER_OFFER,
                    RecipientType.DRIVER, driverId, prefs.getPhone(), null, null,
                    NotificationChannel.SMS, "DRIVER_OFFER", prefs.getLanguage(), vars);
        }
    }

    // ── Manual send (admin API) ───────────────────────────────────

    @Transactional
    public NotificationLogResponse sendManual(ManualNotificationRequest req) {
        Map<String, String> vars = req.getVariables() != null ? req.getVariables() : Map.of();
        NotificationTemplateEngine.RenderedMessage msg =
                templateEngine.render(req.getTemplateKey(), req.getLanguage() != null ? req.getLanguage() : "ar", vars);

        NotificationLog notif = NotificationLog.builder()
                .triggerType(TriggerType.MANUAL)
                .recipientType(req.getRecipientType())
                .recipientId(req.getRecipientId())
                .recipientPhone(req.getPhone())
                .recipientEmail(req.getEmail())
                .recipientFcmToken(req.getFcmToken())
                .orderId(req.getOrderId())
                .trackingCode(req.getTrackingCode())
                .channel(req.getChannel())
                .templateKey(req.getTemplateKey())
                .subject(msg.subject())
                .body(msg.body())
                .maxAttempts(maxRetries)
                .build();

        notif = logRepository.save(notif);
        deliver(notif);
        return NotificationLogResponse.from(logRepository.save(notif));
    }

    // ── Retry ─────────────────────────────────────────────────────

    @Transactional
    public int retryFailed() {
        List<NotificationLog> due = logRepository.findDueRetries(LocalDateTime.now());
        int retried = 0;
        for (NotificationLog notif : due) {
            deliver(notif);
            logRepository.save(notif);
            retried++;
        }
        if (retried > 0) log.info("Retried {} failed notifications", retried);
        return retried;
    }

    // ── Queries ───────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<NotificationLogResponse> getByOrderId(UUID orderId) {
        return logRepository.findByOrderIdOrderByCreatedAtDesc(orderId)
                .stream().map(NotificationLogResponse::from).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Page<NotificationLogResponse> search(NotificationStatus status, NotificationChannel channel,
                                                 UUID orderId, LocalDateTime from, Pageable pageable) {
        return logRepository.search(status, channel, orderId, from, pageable)
                .map(NotificationLogResponse::from);
    }

    // ── Preference management ─────────────────────────────────────

    @Transactional
    public void upsertPreferences(UUID recipientId, RecipientType type,
                                   Map<String, Object> updates) {
        NotificationPreference prefs = prefRepository
                .findByRecipientIdAndRecipientType(recipientId, type)
                .orElse(NotificationPreference.builder()
                        .recipientId(recipientId).recipientType(type).build());

        if (updates.containsKey("smsEnabled"))    prefs.setSmsEnabled((Boolean) updates.get("smsEnabled"));
        if (updates.containsKey("emailEnabled"))  prefs.setEmailEnabled((Boolean) updates.get("emailEnabled"));
        if (updates.containsKey("pushEnabled"))   prefs.setPushEnabled((Boolean) updates.get("pushEnabled"));
        if (updates.containsKey("orderUpdates"))  prefs.setOrderUpdates((Boolean) updates.get("orderUpdates"));
        if (updates.containsKey("etaUpdates"))    prefs.setEtaUpdates((Boolean) updates.get("etaUpdates"));
        if (updates.containsKey("phone"))         prefs.setPhone((String) updates.get("phone"));
        if (updates.containsKey("email"))         prefs.setEmail((String) updates.get("email"));
        if (updates.containsKey("fcmToken"))      prefs.setFcmToken((String) updates.get("fcmToken"));
        if (updates.containsKey("language"))      prefs.setLanguage((String) updates.get("language"));

        prefRepository.save(prefs);
    }

    // ── Core dispatch ─────────────────────────────────────────────

    private void dispatch(UUID orderId, String trackingCode, String orderStatus,
                           TriggerType trigger, RecipientType recipientType, UUID recipientId,
                           String phone, String email, String fcmToken,
                           NotificationChannel channel, String templateKey,
                           String language, Map<String, String> vars) {

        // De-duplication
        String dedupKey = channel + ":" + trigger + ":" + (recipientId != null ? recipientId : phone)
                        + ":" + orderStatus + ":" + trackingCode;
        LocalDateTime dedupSince = LocalDateTime.now().minusSeconds(dedupWindowSeconds);
        if (logRepository.findRecentByDedupKey(dedupKey, dedupSince).isPresent()) {
            log.debug("Skipping duplicate notification: {}", dedupKey);
            return;
        }

        NotificationTemplateEngine.RenderedMessage msg = templateEngine.render(templateKey, language, vars);

        NotificationLog notif = NotificationLog.builder()
                .triggerType(trigger)
                .recipientType(recipientType)
                .recipientId(recipientId)
                .recipientPhone(phone)
                .recipientEmail(email)
                .recipientFcmToken(fcmToken)
                .orderId(orderId)
                .trackingCode(trackingCode)
                .orderStatus(orderStatus)
                .channel(channel)
                .templateKey(templateKey)
                .subject(msg.subject())
                .body(msg.body())
                .maxAttempts(maxRetries)
                .dedupKey(dedupKey)
                .build();

        notif = logRepository.save(notif);
        deliver(notif);
        logRepository.save(notif);
    }

    private void deliver(NotificationLog notif) {
        notif.setAttemptCount(notif.getAttemptCount() + 1);
        try {
            ChannelProvider provider = ctx.getBean(notif.getChannel().name(), ChannelProvider.class);
            String msgId = provider.send(notif);
            notif.setStatus(NotificationStatus.SENT);
            notif.setProviderMessageId(msgId);
            notif.setSentAt(LocalDateTime.now());
            notif.setNextRetryAt(null);
            log.info("Notification sent: {} {} → {}", notif.getChannel(), notif.getTemplateKey(),
                    notif.getRecipientPhone() != null ? notif.getRecipientPhone() : notif.getRecipientEmail());
        } catch (Exception e) {
            notif.setStatus(NotificationStatus.FAILED);
            notif.setFailureReason(e.getMessage());
            if (notif.getAttemptCount() < notif.getMaxAttempts()) {
                // Exponential back-off: 30s, 60s, 120s
                int delaySeconds = retryDelaySeconds * (1 << (notif.getAttemptCount() - 1));
                notif.setNextRetryAt(LocalDateTime.now().plusSeconds(delaySeconds));
            }
            log.warn("Notification FAILED (attempt {}/{}): {} — {}",
                    notif.getAttemptCount(), notif.getMaxAttempts(), notif.getChannel(), e.getMessage());
        }
    }

    // ── Helpers ───────────────────────────────────────────────────

    private boolean isMilestoneStatus(String s) {
        return Set.of("OMS_RECEIVED","PICKED_UP","DELIVERED","DELIVERY_FAILED","CANCELLED").contains(s);
    }

    private NotificationPreference defaultPrefs(UUID recipientId, String phone, String email) {
        return NotificationPreference.builder()
                .recipientId(recipientId).phone(phone).email(email)
                .smsEnabled(true).emailEnabled(true).pushEnabled(true)
                .orderUpdates(true).etaUpdates(true)
                .language("ar")
                .build();
    }

    private String str(Map<String, Object> m, String k) {
        Object v = m.get(k); return v != null ? v.toString() : null;
    }
    private UUID parseUuid(String s) {
        if (s == null) return null; try { return UUID.fromString(s); } catch (Exception e) { return null; }
    }
}
