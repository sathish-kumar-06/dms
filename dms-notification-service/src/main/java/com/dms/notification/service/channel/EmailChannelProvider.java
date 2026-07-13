package com.dms.notification.service.channel;

import com.dms.notification.entity.NotificationLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import jakarta.mail.internet.MimeMessage;
import java.util.UUID;

@Component("EMAIL")
@RequiredArgsConstructor
@Slf4j
public class EmailChannelProvider implements ChannelProvider {

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;

    @Value("${app.notification.email-from:noreply@dms.com}")
    private String from;

    @Value("${app.notification.email-from-name:DMS Delivery}")
    private String fromName;

    @Override
    public String send(NotificationLog notif) throws NotificationDeliveryException {
        if (notif.getRecipientEmail() == null || notif.getRecipientEmail().isBlank()) {
            throw new NotificationDeliveryException("No email address for recipient");
        }
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
            helper.setFrom(from, fromName);
            helper.setTo(notif.getRecipientEmail());
            helper.setSubject(notif.getSubject() != null ? notif.getSubject() : "DMS Update");

            // Try HTML template; fall back to plain text body
            String html = buildHtml(notif);
            helper.setText(notif.getBody(), html);

            mailSender.send(mime);
            String msgId = "EMAIL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            log.info("Email sent to {} subject='{}'", notif.getRecipientEmail(), notif.getSubject());
            return msgId;
        } catch (Exception e) {
            throw new NotificationDeliveryException("Email send failed: " + e.getMessage(), e);
        }
    }

    private String buildHtml(NotificationLog notif) {
        try {
            Context ctx = new Context();
            ctx.setVariable("subject",      notif.getSubject());
            ctx.setVariable("body",         notif.getBody());
            ctx.setVariable("trackingCode", notif.getTrackingCode());
            ctx.setVariable("orderId",      notif.getOrderId());
            return templateEngine.process("notification-base", ctx);
        } catch (Exception e) {
            // Template not found — return plain text wrapped in minimal HTML
            return "<html><body><p>" + notif.getBody() + "</p></body></html>";
        }
    }
}
