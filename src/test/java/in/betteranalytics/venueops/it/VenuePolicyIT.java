package in.betteranalytics.venueops.it;

import com.fasterxml.jackson.databind.JsonNode;
import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Commercial rules are per venue: editable by the owner, audited, and frozen onto each booking at confirmation. */
class VenuePolicyIT extends IntegrationTest {

    static Map<String, Object> policy(List<List<Integer>> tiers, int balanceDueDaysBefore) {
        Map<String, Object> p = new HashMap<>();
        p.put("cancellationTiers", tiers.stream().map(t -> Map.of("minDaysBefore", t.get(0), "refundPct", t.get(1))).toList());
        p.put("advancePct", 25);
        p.put("secondPct", 50);
        p.put("secondDueDaysBefore", 30);
        p.put("balanceDueDaysBefore", balanceDueDaysBefore);
        p.put("halfDayRentPct", 60);
        p.put("sectionRentPct", 55);
        p.put("setupDayRentPct", 50);
        p.put("inHouseDiscountPct", 8);
        return p;
    }

    @Test
    void newVenueStartsWithTheApprovedDefaults() throws Exception {
        TestTenant t = newTenant("pol", TenantPlan.PROFESSIONAL);
        JsonNode p = get("/api/settings/policy", token(t, "COORDINATOR"));
        assertThat(p.get("balanceDueDaysBefore").asInt()).isEqualTo(3);
        assertThat(p.get("halfDayRentPct").asInt()).isEqualTo(60);
        assertThat(p.get("cancellationTiers")).hasSize(4);
        assertThat(p.get("cancellationTiers").get(0).get("refundPct").asInt()).isEqualTo(90);
    }

    @Test
    void onlyTheOwnerChangesPolicyAndTheChangeIsAudited() throws Exception {
        TestTenant t = newTenant("polown", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        Map<String, Object> p = policy(List.of(List.of(45, 80), List.of(0, 0)), 5);

        call(HttpMethod.PUT, "/api/settings/policy", token(t, "MANAGER"), p, 403);
        JsonNode saved = call(HttpMethod.PUT, "/api/settings/policy", owner, p, 200);
        assertThat(saved.get("balanceDueDaysBefore").asInt()).isEqualTo(5);
        assertThat(get("/api/settings/policy", owner).get("cancellationTiers")).hasSize(2);
        assertThat(get("/api/audit", owner).get("content")).anyMatch(a -> a.get("action").asText().equals("POLICY_CHANGED"));
    }

    @Test
    void nonOwnerIsRefusedBeforeTheBodyIsEvenValidated() throws Exception {
        TestTenant t = newTenant("polauth", TenantPlan.PROFESSIONAL);
        call(HttpMethod.PUT, "/api/settings/policy", token(t, "MANAGER"), Map.of(), 403);
    }

    @Test
    void invalidPolicyIsRejected() throws Exception {
        TestTenant t = newTenant("polbad", TenantPlan.PROFESSIONAL);
        JsonNode err = call(HttpMethod.PUT, "/api/settings/policy", token(t, "OWNER"),
                policy(List.of(List.of(30, 150), List.of(0, 0)), 3), 400);
        assertThat(err.get("detail").asText()).contains("refund");
    }

    @Test
    void policyIsPerVenue() throws Exception {
        TestTenant a = newTenant("pola", TenantPlan.PROFESSIONAL);
        TestTenant b = newTenant("polb", TenantPlan.PROFESSIONAL);
        call(HttpMethod.PUT, "/api/settings/policy", token(a, "OWNER"), policy(List.of(List.of(0, 0)), 10), 200);
        assertThat(get("/api/settings/policy", token(b, "OWNER")).get("balanceDueDaysBefore").asInt()).isEqualTo(3);
    }

    @Test
    void newBookingsUseTheCurrentScheduleAndHalfDayRent() throws Exception {
        TestTenant t = newTenant("polbk", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        call(HttpMethod.PUT, "/api/settings/policy", owner, policy(List.of(List.of(0, 0)), 10), 200);
        String hallId = hall(owner, "Banquet", 300, 100000, null);
        LocalDate d = TODAY.plusDays(60);

        String id = book(owner, hallId, d, "MORNING", 100, "CUSTOM").get("id").asText();
        JsonNode sheet = get("/api/bookings/" + id, owner);
        assertThat(new BigDecimal(sheet.get("booking").get("hallRent").asText())).isEqualByComparingTo("60000.00");
        JsonNode inst = sheet.get("dues").get("lines");
        assertThat(inst.get(2).get("dueDate").asText()).isEqualTo(d.minusDays(10).toString());
    }

    @Test
    void cancellationUsesTheTermsTheBookingWasSoldUnder() throws Exception {
        TestTenant t = newTenant("polcx", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Banquet", 300, 60000, null);
        String id = book(owner, hallId, TODAY.plusDays(70), "FULL_DAY", 100, "CUSTOM").get("id").asText();
        created("/api/bookings/" + id + "/payments", owner, Map.of("amount", 100000, "mode", "UPI", "reference", "UTR-1"));

        // The venue tightens its policy after this booking was sold.
        call(HttpMethod.PUT, "/api/settings/policy", owner, policy(List.of(List.of(0, 0)), 3), 200);

        JsonNode c = post("/api/bookings/" + id + "/cancel", owner, Map.of("reason", "Postponed"));
        assertThat(new BigDecimal(c.get("refundAmount").asText())).isEqualByComparingTo("90000.00");
    }
}
