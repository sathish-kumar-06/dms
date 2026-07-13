package com.dms.notification.dto.response;

import com.dms.notification.entity.NotificationLog;
import com.dms.notification.enums.*;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Data @Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NotificationLogResponse {

    private UUID id;
    private TriggerType triggerType;
    private RecipientType recipientType;
    private UUID recipientId;
    private String recipientPhone;
    private String recipientEmail;
    private UUID orderId;
    private String trackingCode;
    private String orderStatus;
    private NotificationChannel channel;
    private String templateKey;
    private String subject;
    private String body;
    private NotificationStatus status;
    private String providerMessageId;
    private String failureReason;
    private Integer attemptCount;
    private Integer maxAttempts;
    private LocalDateTime sentAt;
    private LocalDateTime nextRetryAt;
    private LocalDateTime createdAt;

    public static NotificationLogResponse from(NotificationLog n) {
        return NotificationLogResponse.builder()
                .id(n.getId())
                .triggerType(n.getTriggerType())
                .recipientType(n.getRecipientType())
                .recipientId(n.getRecipientId())
                .recipientPhone(n.getRecipientPhone())
                .recipientEmail(n.getRecipientEmail())
                .orderId(n.getOrderId())
                .trackingCode(n.getTrackingCode())
                .orderStatus(n.getOrderStatus())
                .channel(n.getChannel())
                .templateKey(n.getTemplateKey())
                .subject(n.getSubject())
                .body(n.getBody())
                .status(n.getStatus())
                .providerMessageId(n.getProviderMessageId())
                .failureReason(n.getFailureReason())
                .attemptCount(n.getAttemptCount())
                .maxAttempts(n.getMaxAttempts())
                .sentAt(n.getSentAt())
                .nextRetryAt(n.getNextRetryAt())
                .createdAt(n.getCreatedAt())
                .build();
    }
}
