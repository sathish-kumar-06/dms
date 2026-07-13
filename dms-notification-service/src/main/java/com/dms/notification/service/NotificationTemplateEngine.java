package com.dms.notification.service;

import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * All customer-facing message templates in AR + EN.
 *
 * Template keys map 1-to-1 with order statuses and trigger types.
 * Variables substituted with simple {{var}} placeholders.
 */
@Component
public class NotificationTemplateEngine {

    public record RenderedMessage(String subject, String body) {}

    /**
     * Render a template by key, substituting {{var}} placeholders.
     */
    public RenderedMessage render(String templateKey, String language, Map<String, String> vars) {
        Template tpl = TEMPLATES.getOrDefault(templateKey, TEMPLATES.get("generic"));
        boolean ar = "ar".equalsIgnoreCase(language);
        String subject = substitute(ar ? tpl.subjectAr : tpl.subjectEn, vars);
        String body    = substitute(ar ? tpl.bodyAr    : tpl.bodyEn,    vars);
        return new RenderedMessage(subject, body);
    }

    private String substitute(String text, Map<String, String> vars) {
        if (text == null) return "";
        for (Map.Entry<String, String> e : vars.entrySet()) {
            text = text.replace("{{" + e.getKey() + "}}", e.getValue() != null ? e.getValue() : "");
        }
        return text;
    }

    // ── Template registry ─────────────────────────────────────────

    private record Template(String subjectEn, String bodyEn, String subjectAr, String bodyAr) {}

    private static final Map<String, Template> TEMPLATES = Map.ofEntries(

        // ── Customer: order lifecycle ──────────────────────────────
        Map.entry("ORDER_CONFIRMED", new Template(
            "Order Confirmed",
            "Your order {{trackingCode}} has been confirmed. Track it at {{trackingUrl}}",
            "تم تأكيد طلبك",
            "تم تأكيد طلبك {{trackingCode}}. تتبع طلبك على {{trackingUrl}}"
        )),
        Map.entry("DRIVER_ASSIGNED", new Template(
            "Driver Assigned",
            "A driver has been assigned to your order {{trackingCode}}. They are on their way to pick up your package.",
            "تم تعيين السائق",
            "تم تعيين سائق لطلبك {{trackingCode}}. السائق في طريقه لاستلام طلبك."
        )),
        Map.entry("PICKED_UP", new Template(
            "Order Picked Up",
            "Your order {{trackingCode}} has been picked up and is on its way to you! ETA: {{etaMinutes}} minutes.",
            "تم استلام الطلب",
            "تم استلام طلبك {{trackingCode}} وهو في طريقه إليك! الوقت المتوقع: {{etaMinutes}} دقيقة."
        )),
        Map.entry("IN_TRANSIT", new Template(
            "Order On The Way",
            "Great news! Your order {{trackingCode}} is on its way. Expected arrival in {{etaMinutes}} minutes.",
            "طلبك في الطريق",
            "بشرى سارة! طلبك {{trackingCode}} في الطريق. الوصول المتوقع خلال {{etaMinutes}} دقيقة."
        )),
        Map.entry("NEAR_DESTINATION", new Template(
            "Driver Nearby!",
            "Your driver is almost there! Order {{trackingCode}} will arrive in approximately {{etaMinutes}} minutes.",
            "السائق قريب!",
            "سائقك على وشك الوصول! سيصل طلبك {{trackingCode}} خلال {{etaMinutes}} دقيقة تقريباً."
        )),
        Map.entry("DELIVERED", new Template(
            "Order Delivered ✓",
            "Your order {{trackingCode}} has been successfully delivered. Thank you for choosing DMS!",
            "تم تسليم الطلب ✓",
            "تم تسليم طلبك {{trackingCode}} بنجاح. شكراً لاختيارك DMS!"
        )),
        Map.entry("DELIVERY_FAILED", new Template(
            "Delivery Attempt Failed",
            "We were unable to deliver order {{trackingCode}}. We will try again soon.",
            "فشلت محاولة التسليم",
            "لم نتمكن من تسليم طلبك {{trackingCode}}. سنحاول مرة أخرى قريباً."
        )),
        Map.entry("ORDER_CANCELLED", new Template(
            "Order Cancelled",
            "Your order {{trackingCode}} has been cancelled.",
            "تم إلغاء الطلب",
            "تم إلغاء طلبك {{trackingCode}}."
        )),

        // ── Driver: dispatch offer ─────────────────────────────────
        Map.entry("DRIVER_OFFER", new Template(
            "New Delivery Offer",
            "New order available! Order {{trackingCode}} in {{city}}. Distance: {{distanceKm}} km. Offer expires in {{expiresInMinutes}} min. Accept in the app.",
            "عرض توصيل جديد",
            "طلب جديد متاح! الطلب {{trackingCode}} في {{city}}. المسافة: {{distanceKm}} كم. العرض ينتهي خلال {{expiresInMinutes}} دقيقة. اقبل من التطبيق."
        )),

        // ── Store: package notifications ───────────────────────────
        Map.entry("PACKAGE_READY_CONFIRM", new Template(
            "Package Ready — Please Confirm",
            "Order {{trackingCode}} is ready for dispatch. Please confirm in the DMS Store app.",
            "الطرد جاهز — يرجى التأكيد",
            "الطلب {{trackingCode}} جاهز للإرسال. يرجى التأكيد في تطبيق DMS للمتجر."
        )),
        Map.entry("DRIVER_EN_ROUTE_TO_STORE", new Template(
            "Driver En Route",
            "Driver {{driverName}} is on the way to pick up order {{trackingCode}}. ETA: {{etaMinutes}} min.",
            "السائق في الطريق",
            "السائق {{driverName}} في طريقه لاستلام الطلب {{trackingCode}}. الوصول المتوقع: {{etaMinutes}} دقيقة."
        )),

        // ── Fallback ───────────────────────────────────────────────
        Map.entry("generic", new Template(
            "DMS Update",
            "Your order {{trackingCode}} has been updated.",
            "تحديث DMS",
            "تم تحديث طلبك {{trackingCode}}."
        ))
    );

    /** Map order status → template key for customer SMS/push */
    public static String templateKeyForStatus(String orderStatus) {
        return switch (orderStatus) {
            case "OMS_RECEIVED", "STORE_NOTIFIED" -> "ORDER_CONFIRMED";
            case "DRIVER_ASSIGNED", "DRIVER_ACCEPTED" -> "DRIVER_ASSIGNED";
            case "PICKED_UP"        -> "PICKED_UP";
            case "IN_TRANSIT"       -> "IN_TRANSIT";
            case "NEAR_DESTINATION" -> "NEAR_DESTINATION";
            case "DELIVERED"        -> "DELIVERED";
            case "DELIVERY_FAILED"  -> "DELIVERY_FAILED";
            case "CANCELLED"        -> "ORDER_CANCELLED";
            default -> null;  // no notification for internal statuses
        };
    }
}
