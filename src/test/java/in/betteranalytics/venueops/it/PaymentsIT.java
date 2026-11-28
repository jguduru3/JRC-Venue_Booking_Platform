package in.betteranalytics.venueops.it;

import com.fasterxml.jackson.databind.JsonNode;
import in.betteranalytics.venueops.integration.HmacVerifier;
import in.betteranalytics.venueops.integration.LoggingNotificationGateway;
import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import in.betteranalytics.venueops.tenancy.TenantRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentsIT extends IntegrationTest {

    @Autowired LoggingNotificationGateway notifications;
    @Autowired TenantRepository tenants;

    @Test
    void recordPaymentsReceiptsOutstandingAndGuards() throws Exception {
        TestTenant t = newTenant("pay", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String accounts = token(t, "ACCOUNTS");
        String hallId = hall(owner, "Banquet", 300, 60000, null);
        JsonNode b = book(owner, hallId, TODAY.plusDays(45), "FULL_DAY", 250, "CUSTOM");
        String id = b.get("id").asText();
        BigDecimal total = new BigDecimal(b.get("total").asText());

        JsonNode p = created("/api/bookings/" + id + "/payments", accounts, Map.of("amount", 50000, "mode", "UPI", "reference", "UPI-111"));
        assertThat(p.get("receiptNo").asText()).isEqualTo("RCPT/2026-27/00001");
        assertThat(notifications.sent()).anyMatch(n -> n.template().equals("payment_receipt") && n.to().equals("9876543210"));

        assertThat(call(HttpMethod.POST, "/api/bookings/" + id + "/payments", accounts,
                Map.of("amount", 10, "mode", "UPI", "reference", "UPI-111"), 409).get("code").asText()).isEqualTo("DUPLICATE_PAYMENT");
        assertThat(call(HttpMethod.POST, "/api/bookings/" + id + "/payments", accounts,
                Map.of("amount", total, "mode", "CASH"), 409).get("code").asText()).isEqualTo("OVERPAYMENT");
        call(HttpMethod.POST, "/api/bookings/" + id + "/payments", token(t, "COORDINATOR"), Map.of("amount", 1, "mode", "CASH"), 403);

        JsonNode out = get("/api/payments/outstanding", accounts);
        assertThat(new BigDecimal(out.get("totalOutstanding").asText())).isEqualByComparingTo(total.subtract(new BigDecimal("50000")));
        assertThat(out.get("rows")).hasSize(1);

        assertThat(get("/api/payments?from=" + TODAY + "&to=" + TODAY, accounts)).hasSize(1);
        assertThat(post("/api/bookings/" + id + "/payment-link", accounts, null).get("url").asText()).startsWith("https://");
    }

    @Test
    void nonCashPaymentsNeedAReferenceForReconciliation() throws Exception {
        TestTenant t = newTenant("ref", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String id = book(owner, hall(owner, "Banquet", 300, 60000, null), TODAY.plusDays(30), "FULL_DAY", 100, "CUSTOM").get("id").asText();

        JsonNode err = call(HttpMethod.POST, "/api/bookings/" + id + "/payments", owner, Map.of("amount", 1000, "mode", "UPI"), 400);
        assertThat(err.get("detail").asText()).contains("reference");
        call(HttpMethod.POST, "/api/bookings/" + id + "/payments", owner, Map.of("amount", 1000, "mode", "CHEQUE", "reference", " "), 400);
        created("/api/bookings/" + id + "/payments", owner, Map.of("amount", 1000, "mode", "CASH"));
        created("/api/bookings/" + id + "/payments", owner, Map.of("amount", 1000, "mode", "UPI", "reference", "UTR-REF-1"));
    }

    @Test
    void invoiceIsACompleteTaxDocumentWithoutInternalFields() throws Exception {
        TestTenant t = newTenant("invdoc", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        JsonNode b = book(owner, hall(owner, "Banquet", 300, 60000, null), TODAY.plusDays(30), "FULL_DAY", 100, "CUSTOM");
        String id = b.get("id").asText();
        created("/api/bookings/" + id + "/payments", owner, Map.of("amount", 40000, "mode", "UPI", "reference", "UTR-INV-1"));

        JsonNode inv = post("/api/bookings/" + id + "/invoice", owner, null);
        assertThat(inv.get("bookingReference").asText()).isEqualTo(b.get("reference").asText());
        assertThat(inv.get("seller").get("name").asText()).isEqualTo("invdoc Venue");
        assertThat(inv.get("seller").get("stateCode").asText()).isEqualTo("36");
        assertThat(new BigDecimal(inv.get("paid").asText())).isEqualByComparingTo("40000.00");
        assertThat(new BigDecimal(inv.get("balance").asText()))
                .isEqualByComparingTo(new BigDecimal(inv.get("total").asText()).subtract(new BigDecimal("40000")));
        assertThat(inv.get("lineItems")).isNotEmpty();
        assertThat(inv.has("tenantId")).isFalse();
        assertThat(inv.has("version")).isFalse();

        JsonNode listed = get("/api/invoices", owner).get(0);
        assertThat(listed.get("number").asText()).isEqualTo(inv.get("number").asText());
        assertThat(listed.has("tenantId")).isFalse();
        assertThat(get("/api/invoices/" + inv.get("id").asText(), owner).get("seller").get("name").asText()).isEqualTo("invdoc Venue");
    }

    @Test
    void invoicesAreNumberedPerTenantWithCorrectGstSplit() throws Exception {
        TestTenant t = newTenant("inv", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Banquet", 300, 60000, null);

        String local = book(owner, hallId, TODAY.plusDays(10), "FULL_DAY", 100, "CUSTOM").get("id").asText();
        var corp = bookingBody(hallId, TODAY.plusDays(11), "FULL_DAY", 100, "CUSTOM");
        corp.put("corporate", true);
        corp.put("companyName", "TechNova Pvt Ltd");
        corp.put("gstin", "29AABCT1234K1Z2");
        String interstate = created("/api/bookings", owner, corp).get("id").asText();

        JsonNode i1 = post("/api/bookings/" + local + "/invoice", owner, null);
        JsonNode i2 = post("/api/bookings/" + interstate + "/invoice", owner, null);
        String prefix = t.slug().replaceAll("[^A-Za-z0-9]", "").toUpperCase().substring(0, 6);
        assertThat(i1.get("number").asText()).isEqualTo(prefix + "/2026-27/0001");
        assertThat(i2.get("number").asText()).isEqualTo(prefix + "/2026-27/0002");
        assertThat(new BigDecimal(i1.get("cgst").asText())).isPositive();
        assertThat(new BigDecimal(i1.get("igst").asText())).isZero();
        assertThat(new BigDecimal(i2.get("igst").asText())).isPositive();
        assertThat(i2.get("buyerName").asText()).isEqualTo("TechNova Pvt Ltd");
        // idempotent
        assertThat(post("/api/bookings/" + local + "/invoice", owner, null).get("number").asText()).isEqualTo(i1.get("number").asText());

        // a second tenant starts its own sequence
        TestTenant other = newTenant("inv2", TenantPlan.PROFESSIONAL);
        String o = token(other, "OWNER");
        String h2 = hall(o, "Hall", 300, 60000, null);
        String b2 = book(o, h2, TODAY.plusDays(10), "FULL_DAY", 100, "CUSTOM").get("id").asText();
        assertThat(post("/api/bookings/" + b2 + "/invoice", o, null).get("number").asText()).endsWith("/0001");
    }

    @Test
    void gatewayWebhookRecordsPayment() throws Exception {
        TestTenant t = newTenant("gw", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Banquet", 300, 60000, null);
        String id = book(owner, hallId, TODAY.plusDays(10), "FULL_DAY", 100, "CUSTOM").get("id").asText();
        String secret = tenants.findById(t.id()).orElseThrow().getWebhookSecret();
        String body = "{\"bookingId\":\"" + id + "\",\"amount\":\"25000\",\"gatewayPaymentId\":\"pay_ABC\"}";
        JsonNode r = call(HttpMethod.POST, "/api/webhooks/" + t.slug() + "/payments", null, body, 200,
                Map.of("X-Signature", HmacVerifier.sign(secret, body)));
        assertThat(r.get("receiptNo").asText()).startsWith("RCPT/");
        assertThat(get("/api/bookings/" + id + "/payments", owner)).hasSize(1);
    }
}
