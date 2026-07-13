package com.dms.oms.service;

import com.dms.oms.client.OmsHttpClient;
import com.dms.oms.dto.response.CallbackResponse;
import com.dms.oms.entity.OmsStatusCallback;
import com.dms.oms.enums.OrderStatus;
import com.dms.oms.exception.CallbackExhaustedException;
import com.dms.oms.exception.OrderNotFoundException;
import com.dms.oms.kafka.producer.OmsEventProducer;
import com.dms.oms.repository.OmsStatusCallbackRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OmsCallbackServiceImpl implements OmsCallbackService {

    private final OmsStatusCallbackRepository callbackRepository;
    private final OmsHttpClient omsHttpClient;
    private final OmsEventProducer eventProducer;

    @Value("${oms.callback-path}")
    private String callbackPath;

    @Value("${oms.base-url}")
    private String omsBaseUrl;

    @Value("${app.callback.max-attempts}")
    private int maxAttempts;

    @Value("${app.callback.initial-backoff-seconds}")
    private long initialBackoffSeconds;

    @Value("${app.callback.multiplier}")
    private double multiplier;

    @Value("${app.callback.max-backoff-seconds}")
    private long maxBackoffSeconds;

    // ── Send Callback ─────────────────────────────────────────────

    @Override
    @Transactional
    public void sendCallback(String omsOrderId, UUID dmsOrderId,
                             OrderStatus status, Map<String, Object> payload) {

        String callbackUrl = omsBaseUrl + callbackPath;

        // Persist the callback record before sending
        OmsStatusCallback callback = OmsStatusCallback.builder()
                .omsOrderId(omsOrderId)
                .dmsOrderId(dmsOrderId)
                .status(status)
                .payload(payload)
                .callbackUrl(callbackUrl)
                .maxAttempts(maxAttempts)
                .build();

        callback = callbackRepository.save(callback);

        // Attempt the HTTP call immediately
        attemptDelivery(callback);
    }

    // ── Retry Specific Callback ───────────────────────────────────

    @Override
    @Transactional
    public void retryCallback(UUID callbackId) {
        OmsStatusCallback callback = callbackRepository.findById(callbackId)
                .orElseThrow(() -> new OrderNotFoundException("Callback not found: " + callbackId));

        if (callback.getIsDelivered()) {
            throw new IllegalStateException("Callback already delivered — no retry needed");
        }
        if (callback.isExhausted()) {
            throw new CallbackExhaustedException(
                    "Callback exhausted (" + callback.getAttemptCount() + " attempts). " +
                    "Reset attempt count to retry.");
        }

        attemptDelivery(callback);
    }

    // ── Query Methods ─────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public Page<CallbackResponse> getPendingCallbacks(Pageable pageable) {
        return callbackRepository.findByIsDelivered(false, pageable)
                .map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CallbackResponse> getCallbackLogs(String omsOrderId, Pageable pageable) {
        return callbackRepository.findByOmsOrderId(omsOrderId, pageable)
                .map(this::toResponse);
    }

    // ── Core HTTP Delivery ────────────────────────────────────────

    private void attemptDelivery(OmsStatusCallback callback) {
        callback.setAttemptCount(callback.getAttemptCount() + 1);

        try {
            OmsHttpClient.CallbackResult result =
                    omsHttpClient.sendCallback(callback.getCallbackUrl(), callback.getPayload());

            if (result.isSuccess()) {
                // ✅ Delivered
                callback.setIsDelivered(true);
                callback.setDeliveredAt(LocalDateTime.now());
                callback.setHttpStatusCode(result.getStatusCode());
                callback.setResponseBody(result.getBody());
                callback.setNextRetryAt(null);
                callbackRepository.save(callback);

                log.info("Callback delivered ✓ omsOrderId={}, status={}, attempt={}/{}",
                        callback.getOmsOrderId(), callback.getStatus(),
                        callback.getAttemptCount(), callback.getMaxAttempts());

            } else {
                // ❌ HTTP error — schedule retry
                handleFailure(callback, result.getStatusCode(),
                        "HTTP " + result.getStatusCode() + ": " + result.getBody());
            }

        } catch (Exception e) {
            // ❌ Network/timeout error
            handleFailure(callback, 0, "Connection error: " + e.getMessage());
        }
    }

    private void handleFailure(OmsStatusCallback callback, int httpStatus, String error) {
        callback.setHttpStatusCode(httpStatus);
        callback.setResponseBody(error);

        if (callback.canRetry()) {
            // Calculate exponential backoff
            long backoffSeconds = Math.min(
                    (long) (initialBackoffSeconds * Math.pow(multiplier, callback.getAttemptCount() - 1)),
                    maxBackoffSeconds
            );
            callback.setNextRetryAt(LocalDateTime.now().plusSeconds(backoffSeconds));
            callbackRepository.save(callback);

            log.warn("Callback failed — retry in {}s. omsOrderId={}, attempt={}/{}, error={}",
                    backoffSeconds, callback.getOmsOrderId(),
                    callback.getAttemptCount(), callback.getMaxAttempts(), error);

            // Publish failed event for observability
            eventProducer.publishCallbackFailed(
                    callback.getId(), callback.getOmsOrderId(),
                    callback.getAttemptCount(), callback.getMaxAttempts(),
                    callback.getNextRetryAt().toString(), httpStatus, error
            );

        } else {
            // 🚨 All attempts exhausted
            callback.setNextRetryAt(null);
            callbackRepository.save(callback);

            log.error("Callback EXHAUSTED after {} attempts. omsOrderId={}, status={}",
                    callback.getAttemptCount(), callback.getOmsOrderId(), callback.getStatus());

            eventProducer.publishCallbackFailed(
                    callback.getId(), callback.getOmsOrderId(),
                    callback.getAttemptCount(), callback.getMaxAttempts(),
                    null, httpStatus, "EXHAUSTED: " + error
            );
        }
    }

    private CallbackResponse toResponse(OmsStatusCallback c) {
        return CallbackResponse.builder()
                .id(c.getId())
                .omsOrderId(c.getOmsOrderId())
                .dmsOrderId(c.getDmsOrderId())
                .status(c.getStatus())
                .attemptCount(c.getAttemptCount())
                .maxAttempts(c.getMaxAttempts())
                .isDelivered(c.getIsDelivered())
                .httpStatusCode(c.getHttpStatusCode())
                .nextRetryAt(c.getNextRetryAt())
                .deliveredAt(c.getDeliveredAt())
                .createdAt(c.getCreatedAt())
                .build();
    }
}
