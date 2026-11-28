package in.betteranalytics.venueops.it;

import com.fasterxml.jackson.databind.JsonNode;
import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CorporateIT extends IntegrationTest {

    Map<String, Object> corpEnquiry() {
        return Map.of("customerName", "TechNova", "phone", "9876500003", "eventType", "Conference", "source", "CORPORATE",
                "corporate", true, "companyName", "TechNova Pvt Ltd");
    }

    List<Map<String, Object>> lines() {
        return List.of(Map.of("code", "HALL", "description", "Conference hall · 2 days", "quantity", 2, "unitPrice", 20000),
                Map.of("code", "AV", "description", "Projector + PA", "quantity", 1, "unitPrice", 14000));
    }

    @Test
    void trialPlanCannotUseConventionModules() throws Exception {
        TestTenant t = newTenant("ctrial", TenantPlan.TRIAL);
        String owner = token(t, "OWNER");
        String enq = created("/api/enquiries", owner, corpEnquiry()).get("id").asText();
        JsonNode err = call(HttpMethod.POST, "/api/corporate/quotations", owner, Map.of("enquiryId", enq, "lineItems", lines()), 409);
        assertThat(err.get("code").asText()).isEqualTo("PLAN_UPGRADE_REQUIRED");
    }

    @Test
    void quotationLifecycleAndExpiry() throws Exception {
        TestTenant t = newTenant("quote", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String enq = created("/api/enquiries", owner, corpEnquiry()).get("id").asText();
        JsonNode q = created("/api/corporate/quotations", owner, Map.of("enquiryId", enq, "lineItems", lines()));
        assertThat(new BigDecimal(q.get("taxable").asText())).isEqualByComparingTo("54000.00");
        assertThat(new BigDecimal(q.get("total").asText())).isEqualByComparingTo("63720.00");
        assertThat(q.get("number").asText()).contains("/Q/2026-27/0001");
        assertThat(post("/api/corporate/quotations/" + q.get("id").asText() + "/status", owner, Map.of("status", "ACCEPTED"))
                .get("status").asText()).isEqualTo("ACCEPTED");

        JsonNode q2 = created("/api/corporate/quotations", owner, Map.of("enquiryId", enq, "lineItems", lines()));
        clock.advance(Duration.ofDays(16));
        assertThat(call(HttpMethod.POST, "/api/corporate/quotations/" + q2.get("id").asText() + "/status", owner,
                Map.of("status", "ACCEPTED"), 409).get("code").asText()).isEqualTo("QUOTE_EXPIRED");
    }

    @Test
    void depositsAndMeteredUtilities() throws Exception {
        TestTenant t = newTenant("dep", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Expo Hall", 2000, 200000, null);
        String b = book(owner, hallId, TODAY.plusDays(15), "FULL_DAY", 400, "CUSTOM").get("id").asText();

        JsonNode d = created("/api/corporate/deposits", owner, Map.of("bookingId", b, "amount", 100000));
        assertThat(get("/api/corporate/deposits", owner)).hasSize(1);
        JsonNode s = post("/api/corporate/deposits/" + d.get("id").asText() + "/settle", owner, Map.of("deductions", 12500, "notes", "Broken chairs"));
        assertThat(new BigDecimal(s.get("refundedAmount").asText())).isEqualByComparingTo("87500.00");
        call(HttpMethod.POST, "/api/corporate/deposits/" + d.get("id").asText() + "/settle", owner, Map.of("deductions", 0), 409);

        JsonNode u = created("/api/corporate/utilities", owner, Map.of("bookingId", b, "openingKwh", 1200, "closingKwh", 1850, "ratePerKwh", 12));
        assertThat(new BigDecimal(u.get("amount").asText())).isEqualByComparingTo("7800.00");
        call(HttpMethod.POST, "/api/corporate/utilities", owner, Map.of("bookingId", b, "openingKwh", 10, "closingKwh", 5, "ratePerKwh", 12), 400);
    }
}
