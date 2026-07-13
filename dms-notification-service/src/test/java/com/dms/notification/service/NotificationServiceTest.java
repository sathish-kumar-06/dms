package com.dms.notification.service;

import com.dms.notification.dto.request.ManualNotificationRequest;
import com.dms.notification.entity.*;
import com.dms.notification.enums.*;
import com.dms.notification.repository.*;
import com.dms.notification.service.channel.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationService Tests")
class NotificationServiceTest {

    @Mock private NotificationLogRepository       logRepository;
    @Mock private NotificationPreferenceRepository prefRepository;
    @Mock private NotificationTemplateEngine       templateEngine;
    @Mock private ApplicationContext               appCtx;

    @InjectMocks private NotificationService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "maxRetries",          3);
        ReflectionTestUtils.setField(service, "retryDelaySeconds",   30);
        ReflectionTestUtils.setField(service, "dedupWindowSeconds",  60);
    }

    // ── notifyOrderStatusChanged ──────────────────────────────────

    @Test
    @DisplayName("DELIVERED status sends SMS + email (milestone)")
    void notifyOrderStatus_delivered_sendsMultipleChannels() {
        UUID customerId = UUID.randomUUID();
        Map<String, Object> event = new HashMap<>();
        event.put("status",        "DELIVERED");
        event.put("orderId",       UUID.randomUUID().toString());
        event.put("trackingCode",  "STR-TEST1234");
        event.put("customerId",    customerId.toString());
        event.put("customerPhone", "+966501234567");
        event.put("customerEmail", "customer@example.com");

        NotificationPreference prefs = NotificationPreference.builder()
                .recipientId(customerId).recipientType(RecipientType.CUSTOMER)
                .smsEnabled(true).emailEnabled(true).pushEnabled(false)
                .orderUpdates(true).language("ar").build();

        when(prefRepository.findByRecipientIdAndRecipientType(customerId, RecipientType.CUSTOMER))
                .thenReturn(Optional.of(prefs));
        when(logRepository.findRecentByDedupKey(any(), any())).thenReturn(Optional.empty());
        when(templateEngine.render(anyString(), anyString(), anyMap()))
                .thenReturn(new NotificationTemplateEngine.RenderedMessage("تم التسليم", "تم تسليم طلبك بنجاح"));

        ChannelProvider stubProvider = log -> "STUB-001";
        when(appCtx.getBean("SMS", ChannelProvider.class)).thenReturn(stubProvider);
        when(appCtx.getBean("EMAIL", ChannelProvider.class)).thenReturn(stubProvider);
        when(logRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.notifyOrderStatusChanged(event);

        // SMS + EMAIL (milestone) = 2 saves before send + 2 saves after send
        verify(logRepository, atLeast(2)).save(any());
        verify(appCtx).getBean("SMS", ChannelProvider.class);
        verify(appCtx).getBean("EMAIL", ChannelProvider.class);
    }

    @Test
    @DisplayName("Internal status (STORE_NOTIFIED) with no template key → no notification")
    void notifyOrderStatus_internalStatus_skipped() {
        Map<String, Object> event = Map.of(
            "status", "PICKUP_IN_PROGRESS",
            "orderId", UUID.randomUUID().toString()
        );
        // PICKUP_IN_PROGRESS has no customer template key
        service.notifyOrderStatusChanged(event);
        verifyNoInteractions(logRepository);
    }

    @Test
    @DisplayName("Customer with orderUpdates=false receives nothing")
    void notifyOrderStatus_optedOut_skipped() {
        UUID customerId = UUID.randomUUID();
        Map<String, Object> event = new HashMap<>();
        event.put("status",       "IN_TRANSIT");
        event.put("orderId",      UUID.randomUUID().toString());
        event.put("trackingCode", "STR-TEST5678");
        event.put("customerId",   customerId.toString());

        NotificationPreference prefs = NotificationPreference.builder()
                .recipientId(customerId).recipientType(RecipientType.CUSTOMER)
                .orderUpdates(false).build();
        when(prefRepository.findByRecipientIdAndRecipientType(customerId, RecipientType.CUSTOMER))
                .thenReturn(Optional.of(prefs));

        service.notifyOrderStatusChanged(event);
        verifyNoInteractions(logRepository);
    }

    @Test
    @DisplayName("Duplicate within dedup window is skipped")
    void notifyOrderStatus_duplicate_skipped() {
        UUID customerId = UUID.randomUUID();
        Map<String, Object> event = new HashMap<>();
        event.put("status",        "IN_TRANSIT");
        event.put("orderId",       UUID.randomUUID().toString());
        event.put("trackingCode",  "STR-DUP001");
        event.put("customerId",    customerId.toString());
        event.put("customerPhone", "+966501234567");

        NotificationPreference prefs = NotificationPreference.builder()
                .recipientId(customerId).recipientType(RecipientType.CUSTOMER)
                .smsEnabled(true).emailEnabled(false).pushEnabled(false)
                .orderUpdates(true).language("ar").build();
        when(prefRepository.findByRecipientIdAndRecipientType(customerId, RecipientType.CUSTOMER))
                .thenReturn(Optional.of(prefs));

        // Simulate existing record within dedup window
        when(logRepository.findRecentByDedupKey(any(), any()))
                .thenReturn(Optional.of(new NotificationLog()));

        service.notifyOrderStatusChanged(event);
        verify(logRepository, never()).save(any());
    }

    // ── retryFailed ───────────────────────────────────────────────

    @Test
    @DisplayName("retryFailed retries eligible failed notifications")
    void retryFailed_retriesEligible() {
        NotificationLog failed = NotificationLog.builder()
                .id(UUID.randomUUID())
                .channel(NotificationChannel.SMS)
                .templateKey("IN_TRANSIT")
                .recipientPhone("+966501234567")
                .status(NotificationStatus.FAILED)
                .attemptCount(1).maxAttempts(3)
                .build();

        when(logRepository.findDueRetries(any())).thenReturn(List.of(failed));
        ChannelProvider stubProvider = log -> "RETRY-001";
        when(appCtx.getBean("SMS", ChannelProvider.class)).thenReturn(stubProvider);
        when(logRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        int count = service.retryFailed();

        assertThat(count).isEqualTo(1);
        assertThat(failed.getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    @DisplayName("retryFailed marks FAILED and schedules next retry on provider error")
    void retryFailed_providerError_setsNextRetry() {
        NotificationLog failed = NotificationLog.builder()
                .id(UUID.randomUUID())
                .channel(NotificationChannel.SMS)
                .templateKey("IN_TRANSIT")
                .recipientPhone("+966501234567")
                .status(NotificationStatus.FAILED)
                .attemptCount(1).maxAttempts(3)
                .build();

        when(logRepository.findDueRetries(any())).thenReturn(List.of(failed));
        ChannelProvider errorProvider = log -> { throw new ChannelProvider.NotificationDeliveryException("Network error"); };
        when(appCtx.getBean("SMS", ChannelProvider.class)).thenReturn(errorProvider);
        when(logRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.retryFailed();

        assertThat(failed.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(failed.getNextRetryAt()).isNotNull();
        assertThat(failed.getAttemptCount()).isEqualTo(2);
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationTemplateEngine Tests")
class NotificationTemplateEngineTest {

    private final NotificationTemplateEngine engine = new NotificationTemplateEngine();

    @Test
    @DisplayName("Renders Arabic template with variable substitution")
    void render_arabic_substitutesVars() {
        Map<String, String> vars = Map.of(
            "trackingCode", "STR-ABCD1234",
            "etaMinutes", "15",
            "trackingUrl", "https://track.dms.com/STR-ABCD1234"
        );
        var msg = engine.render("PICKED_UP", "ar", vars);
        assertThat(msg.body()).contains("STR-ABCD1234");
        assertThat(msg.body()).contains("15");
        assertThat(msg.body()).doesNotContain("{{");  // no unresolved placeholders
    }

    @Test
    @DisplayName("Renders English template")
    void render_english_correctLanguage() {
        var msg = engine.render("DELIVERED", "en", Map.of("trackingCode", "ORD-9999"));
        assertThat(msg.subject()).contains("Delivered");
        assertThat(msg.body()).contains("ORD-9999");
    }

    @Test
    @DisplayName("Unknown template key falls back to generic")
    void render_unknownKey_usesGeneric() {
        var msg = engine.render("UNKNOWN_KEY", "en", Map.of("trackingCode", "X"));
        assertThat(msg.subject()).isEqualTo("DMS Update");
    }

    @Test
    @DisplayName("templateKeyForStatus returns null for internal statuses")
    void templateKeyForStatus_internal_null() {
        assertThat(NotificationTemplateEngine.templateKeyForStatus("PICKUP_IN_PROGRESS")).isNull();
        assertThat(NotificationTemplateEngine.templateKeyForStatus("STORE_NOTIFIED")).isNotNull();
    }
}
