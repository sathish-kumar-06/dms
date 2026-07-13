package com.dms.notification.service.channel;

import com.dms.notification.entity.NotificationLog;

/**
 * Contract for a notification delivery channel.
 * Each implementation (SMS, Email, Push, InApp) is injected by name.
 */
public interface ChannelProvider {

    /**
     * Attempt to send the notification.
     * @return provider-assigned message ID on success
     * @throws NotificationDeliveryException on hard failure
     */
    String send(NotificationLog log) throws NotificationDeliveryException;

    class NotificationDeliveryException extends RuntimeException {
        public NotificationDeliveryException(String msg) { super(msg); }
        public NotificationDeliveryException(String msg, Throwable cause) { super(msg, cause); }
    }
}
