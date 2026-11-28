package in.betteranalytics.venueops.publicapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import in.betteranalytics.venueops.enquiries.Enquiry;
import in.betteranalytics.venueops.enquiries.EnquiryService;
import in.betteranalytics.venueops.enquiries.EnquirySource;
import in.betteranalytics.venueops.integration.HmacVerifier;
import in.betteranalytics.venueops.payments.Payment;
import in.betteranalytics.venueops.payments.PaymentMode;
import in.betteranalytics.venueops.payments.PaymentService;
import in.betteranalytics.venueops.tenancy.Tenant;
import in.betteranalytics.venueops.tenancy.TenantContext;
import in.betteranalytics.venueops.tenancy.TenantRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Inbound integrations, signed with HMAC-SHA256(body, tenant.webhookSecret) in X-Signature.
 * enquiries: AI voice agent / WhatsApp bot / website form. payments: gateway "payment captured" callback.
 */
@RestController
@RequestMapping("/api/webhooks/{slug}")
public class WebhookController {
    private final TenantRepository tenants;
    private final EnquiryService enquiries;
    private final PaymentService payments;
    private final ObjectMapper json;

    public WebhookController(TenantRepository tenants, EnquiryService enquiries, PaymentService payments, ObjectMapper json) {
        this.tenants = tenants;
        this.enquiries = enquiries;
        this.payments = payments;
        this.json = json;
    }

    @PostMapping("/enquiries")
    public ResponseEntity<Map<String, Object>> enquiry(@PathVariable String slug, @RequestHeader(value = "X-Signature", required = false) String sig,
                                                       @RequestBody String body) throws Exception {
        Optional<Tenant> t = verified(slug, body, sig);
        if (t.isEmpty()) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        JsonNode n = json.readTree(body);
        Enquiry e = TenantContext.runAs(t.get().getId(), () -> enquiries.create(new EnquiryService.NewEnquiry(
                text(n, "name"), text(n, "phone"), text(n, "email"), Optional.ofNullable(text(n, "eventType")).orElse("Wedding"),
                n.hasNonNull("eventDate") ? LocalDate.parse(n.get("eventDate").asText()) : null,
                n.hasNonNull("guests") ? n.get("guests").asInt() : null,
                EnquirySource.valueOf(Optional.ofNullable(text(n, "source")).orElse("AI_VOICE")),
                null, null, n.path("corporate").asBoolean(false), text(n, "company"), text(n, "gstin"), text(n, "notes"))));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("enquiryId", e.getId(), "owner", String.valueOf(e.getOwner())));
    }

    @PostMapping("/payments")
    public ResponseEntity<Map<String, Object>> payment(@PathVariable String slug, @RequestHeader(value = "X-Signature", required = false) String sig,
                                                       @RequestBody String body) throws Exception {
        Optional<Tenant> t = verified(slug, body, sig);
        if (t.isEmpty()) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        JsonNode n = json.readTree(body);
        UUID bookingId = UUID.fromString(n.get("bookingId").asText());
        BigDecimal amount = new BigDecimal(n.get("amount").asText());
        String ref = n.get("gatewayPaymentId").asText();
        Payment p = TenantContext.runAs(t.get().getId(), () -> payments.recordForBooking(bookingId, amount, PaymentMode.GATEWAY, ref));
        return ResponseEntity.ok(Map.of("receiptNo", p.getReceiptNo()));
    }

    private Optional<Tenant> verified(String slug, String body, String sig) {
        return tenants.findBySlug(slug).filter(t -> HmacVerifier.verify(t.getWebhookSecret(), body, sig));
    }

    private static String text(JsonNode n, String f) {
        return n.hasNonNull(f) ? n.get(f).asText() : null;
    }
}
