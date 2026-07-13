package com.dms.notification.dto.request;

import com.dms.notification.enums.NotificationChannel;
import com.dms.notification.enums.RecipientType;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.util.Map;
import java.util.UUID;

@Data
public class ManualNotificationRequest {

    @NotNull(message = "Channel is required")
    private NotificationChannel channel;

    @NotNull(message = "Recipient type is required")
    private RecipientType recipientType;

    private UUID recipientId;

    @Pattern(regexp = "^\\+?[1-9]\\d{7,14}$", message = "Invalid phone number")
    private String phone;

    @Email
    private String email;

    private String fcmToken;

    private UUID orderId;
    private String trackingCode;

    @NotBlank(message = "Template key is required")
    private String templateKey;

    private String language = "ar";

    // Variables to inject into the template: {{trackingCode}}, {{etaMinutes}} etc.
    private Map<String, String> variables;
}
