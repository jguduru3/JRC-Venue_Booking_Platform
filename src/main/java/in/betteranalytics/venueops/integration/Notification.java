package in.betteranalytics.venueops.integration;

import java.util.Map;

/** An outbound message. Templates map to approved WhatsApp/SMS (DLT) templates per tenant. */
public record Notification(Channel channel, String to, String template, Map<String, String> params) {
    public enum Channel { WHATSAPP, SMS, EMAIL }
}
