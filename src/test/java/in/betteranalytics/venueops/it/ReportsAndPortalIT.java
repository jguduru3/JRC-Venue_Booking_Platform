package in.betteranalytics.venueops.it;

import com.fasterxml.jackson.databind.JsonNode;
import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ReportsAndPortalIT extends IntegrationTest {

    @Test
    void todayIncludesTwelveWeeksOfEnquiryCountsEndingWithTheLastSevenDays() throws Exception {
        TestTenant t = newTenant("trend", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        for (int i = 0; i < 2; i++) {
            created("/api/enquiries", owner, Map.of("customerName", "Lead " + i, "phone", "987650020" + i,
                    "eventType", "Wedding", "source", "PHONE"));
        }

        JsonNode weeks = get("/api/reports/today", owner).get("enquiriesPerWeek");
        assertThat(weeks).hasSize(12);
        assertThat(weeks.get(0).get("weekStart").asText()).isEqualTo(TODAY.minusDays(83).toString());
        assertThat(weeks.get(11).get("weekStart").asText()).isEqualTo(TODAY.minusDays(6).toString());
        assertThat(weeks.get(11).get("count").asInt()).isEqualTo(2);
        int total = 0;
        for (JsonNode w : weeks) total += w.get("count").asInt();
        assertThat(total).isEqualTo(2);
    }

    @Test
    void todayDashboardAggregatesEverything() throws Exception {
        TestTenant t = newTenant("rep", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Mandapam", 1000, 150000, null);
        String second = hall(owner, "Banquet", 300, 60000, null);
        JsonNode b1 = book(owner, hallId, TODAY.plusDays(6), "EVENING", 600, "IN_HOUSE");
        book(owner, second, TODAY.plusDays(13), "FULL_DAY", 250, "CUSTOM");
        created("/api/bookings/" + b1.get("id").asText() + "/payments", owner, Map.of("amount", 100000, "mode", "UPI", "reference", "UTR-REP-1"));
        created("/api/enquiries", owner, Map.of("customerName", "Lead", "phone", "9876500100", "eventType", "Wedding", "source", "PHONE"));
        created("/api/issues", owner, Map.of("area", "AC", "description", "AC down", "priority", "HIGH"));

        JsonNode today = get("/api/reports/today", owner);
        assertThat(today.get("nextEvent").get("reference").asText()).isEqualTo(b1.get("reference").asText());
        assertThat(today.get("nextEvent").get("readinessPct").asInt()).isZero();
        assertThat(today.get("kpis").get("confirmedNext90Count").asInt()).isEqualTo(2);
        assertThat(new BigDecimal(today.get("kpis").get("collectedThisMonth").asText())).isEqualByComparingTo("100000.00");
        assertThat(today.get("kpis").get("newEnquiries7d").asInt()).isEqualTo(1);
        assertThat(today.get("kpis").get("busyHallDays30").asInt()).isEqualTo(2);
        assertThat(today.get("hallsToday")).hasSize(2);
        assertThat(today.get("upcoming")).hasSize(1);
        assertThat(today.get("attention").toString()).contains("AC down");

        JsonNode monthly = get("/api/reports/monthly?months=3", owner);
        assertThat(monthly).hasSize(3);
        assertThat(new BigDecimal(monthly.get(2).get("collected").asText())).isEqualByComparingTo("100000.00");
    }

    @Test
    void customerSeesOnlyTheirOwnBooking() throws Exception {
        TestTenant t = newTenant("portal", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Banquet", 300, 60000, null);
        String mine = book(owner, hallId, TODAY.plusDays(20), "FULL_DAY", 200, "CUSTOM").get("id").asText();
        created("/api/vendors", owner, Map.of("category", "PHOTO", "name", "Lens Studio", "inHouse", false));

        String cust = customerToken(t, mine);
        assertThat(get("/api/portal/booking", cust).get("booking").get("id").asText()).isEqualTo(mine);
        assertThat(get("/api/portal/vendors", cust)).hasSize(1);
        assertThat(post("/api/portal/payment-link", cust, null).get("url").asText()).isNotBlank();
        JsonNode issue = created("/api/portal/issues", cust, Map.of("description", "Washroom tap leaking", "withPhoto", false));
        assertThat(issue.get("issue").get("source").asText()).isEqualTo("GUEST");
        call(HttpMethod.GET, "/api/bookings/" + mine, cust, null, 403);

        // a customer token for another venue's booking id finds nothing here
        TestTenant other = newTenant("portal2", TenantPlan.PROFESSIONAL);
        call(HttpMethod.GET, "/api/portal/booking", customerToken(other, mine), null, 404);
        call(HttpMethod.GET, "/api/portal/booking", token(t, "OWNER"), null, 403);
    }
}
