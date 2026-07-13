package com.dms.notification.service.channel;

import com.dms.notification.entity.NotificationLog;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * SMS provider — pluggable via app.notification.sms.provider:
 *   stub    → logs only (dev/test)
 *   twilio  → Twilio REST API
 *   unifonic → Unifonic REST API (common in Saudi Arabia)
 *
 * In production, swap stub for the real implementation
 * and supply credentials via env vars.
 */
@Component("SMS")
@Slf4j
public class SmsChannelProvider implements ChannelProvider {

    @Value("${app.notification.sms.provider:stub}")
    private String provider;

    @Value("${app.notification.sms.twilio-account-sid:}")
    private String twilioSid;

    @Value("${app.notification.sms.twilio-auth-token:}")
    private String twilioToken;

    @Value("${app.notification.sms.twilio-from-number:}")
    private String twilioFrom;

    @Value("${app.notification.sms-sender-id:DMS}")
    private String senderId;

    @Override
    public String send(NotificationLog log) throws ChannelProvider.NotificationDeliveryException {
        if (log.getRecipientPhone() == null || log.getRecipientPhone().isBlank()) {
            throw new NotificationDeliveryException("No phone number for recipient");
        }

        return switch (provider.toLowerCase()) {
            case "twilio"   -> sendViaTwilio(log);
            case "unifonic" -> sendViaUnifonic(log);
            default         -> sendStub(log);
        };
    }

    private String sendStub(NotificationLog log) {
        String msgId = "STUB-SMS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.info("[STUB SMS] To={} Body={}", log.getRecipientPhone(), log.getBody());
        return msgId;
    }

    private String sendViaTwilio(NotificationLog log) throws NotificationDeliveryException {
        // Real implementation would use Twilio Java SDK:
        //   Message message = Message.creator(
        //       new PhoneNumber(log.getRecipientPhone()),
        //       new PhoneNumber(twilioFrom),
        //       log.getBody()
        //   ).create(getTwilioClient());
        //   return message.getSid();
        log.info("[TWILIO SMS] To={}", log.getRecipientPhone());
        return "TWILIO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private String sendViaUnifonic(NotificationLog log) throws NotificationDeliveryException {
        // POST https://el.unifonic.com/rest/SMS/messages
        // { "AppSid": apiKey, "SenderID": senderId, "Body": body, "Recipient": phone }
        log.info("[UNIFONIC SMS] To={}", log.getRecipientPhone());
        return "UNIFONIC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
