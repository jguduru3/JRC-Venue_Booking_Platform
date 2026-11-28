package in.betteranalytics.venueops.it;

import com.fasterxml.jackson.databind.JsonNode;
import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Exhibition stalls and delegate registration. */
class ConventionIT extends IntegrationTest {

    @Test
    void expoStallsHoldConfirmInvoicePay() throws Exception {
        TestTenant t = newTenant("expo", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Grand Lawn", 2000, 250000, null);
        JsonNode expo = created("/api/expos", owner, Map.of("name", "Wedding Expo", "hallId", hallId, "startDate", TODAY.plusDays(60).toString(),
                "days", 3, "venueRun", true, "rows", 2, "cols", 3, "stallSizeSqft", 100, "stallPrice", 45000));
        String expoId = expo.get("id").asText();

        JsonNode stalls = get("/api/expos/" + expoId + "/stalls", owner);
        assertThat(stalls).hasSize(6);
        assertThat(stalls.get(0).get("code").asText()).isEqualTo("A1");
        String a1 = stalls.get(0).get("id").asText();

        call(HttpMethod.POST, "/api/expos/stalls/" + a1 + "/confirm", owner, null, 409);
        post("/api/expos/stalls/" + a1 + "/hold", owner, Map.of("exhibitorName", "Kalanjali", "exhibitorPhone", "9000000001",
                "exhibitorGstin", "36AAACK1234A1Z5", "holdDays", 3));
        call(HttpMethod.POST, "/api/expos/stalls/" + a1 + "/hold", owner, Map.of("exhibitorName", "Other", "exhibitorPhone", "9000000002", "holdDays", 3), 409);
        JsonNode booked = post("/api/expos/stalls/" + a1 + "/confirm", owner, Map.of("powerKw", 2, "furniture", "2 chairs, 1 table"));
        assertThat(booked.get("status").asText()).isEqualTo("BOOKED");
        assertThat(booked.get("invoiceId").asText()).isNotBlank();
        call(HttpMethod.POST, "/api/expos/stalls/" + a1 + "/release", owner, null, 409);

        created("/api/expos/stalls/" + a1 + "/payments", owner, Map.of("amount", 25000, "mode", "BANK_TRANSFER", "reference", "NEFT-EXPO-1"));
        call(HttpMethod.POST, "/api/expos/stalls/" + a1 + "/payments", owner, Map.of("amount", 100000, "mode", "CASH"), 409);

        JsonNode s = get("/api/expos/" + expoId + "/summary", owner);
        assertThat(s.get("booked").asInt()).isEqualTo(1);
        assertThat(s.get("free").asInt()).isEqualTo(5);
        assertThat(new BigDecimal(s.get("revenueInclGst").asText())).isEqualByComparingTo("53100.00");
        assertThat(new BigDecimal(s.get("collected").asText())).isEqualByComparingTo("25000.00");

        // the expo occupies the hall
        call(HttpMethod.POST, "/api/bookings", owner, bookingBody(hallId, TODAY.plusDays(61), "MORNING", 100, "CUSTOM"), 409);
    }

    @Test
    void expiredHoldsAreReleasedByTheDailyJob() throws Exception {
        TestTenant t = newTenant("hold", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Lawn", 2000, 250000, null);
        String expoId = created("/api/expos", owner, Map.of("name", "Pharma Expo", "hallId", hallId, "startDate", TODAY.plusDays(60).toString(),
                "days", 2, "venueRun", true, "rows", 1, "cols", 2, "stallSizeSqft", 100, "stallPrice", 30000)).get("id").asText();
        String a1 = get("/api/expos/" + expoId + "/stalls", owner).get(0).get("id").asText();
        post("/api/expos/stalls/" + a1 + "/hold", owner, Map.of("exhibitorName", "X", "exhibitorPhone", "9000000003", "holdDays", 2));
        clock.advance(java.time.Duration.ofDays(4));
        call(HttpMethod.POST, "/internal/jobs/daily", null, null, 200, Map.of("X-Jobs-Token", "test-jobs-token"));
        assertThat(get("/api/expos/" + expoId + "/stalls", owner).get(0).get("status").asText()).isEqualTo("FREE");
    }

    @Test
    void delegatesRegisterImportAndCheckIn() throws Exception {
        TestTenant t = newTenant("dlg", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Conference Room", 80, 20000, null);
        String b = book(owner, hallId, TODAY.plusDays(10), "FULL_DAY", 3, "CUSTOM").get("id").asText();

        JsonNode d = created("/api/delegates", owner, Map.of("bookingId", b, "name", "Asha Rao", "phone", "9000000010", "type", "speaker"));
        String pass = d.get("passCode").asText();
        assertThat(pass).hasSize(8);
        assertThat(d.get("delegateType").asText()).isEqualTo("SPEAKER");

        JsonNode imported = created("/api/delegates/import", owner, Map.of("bookingId", b,
                "csv", "name,email,phone,company,type\nRavi K,ravi@x.com,9000000011,Nexus,DELEGATE\nMeena S,,,,MEDIA"));
        assertThat(imported).hasSize(2);
        assertThat(call(HttpMethod.POST, "/api/delegates", owner, Map.of("bookingId", b, "name", "Fourth"), 409).get("code").asText())
                .isEqualTo("REGISTRATION_FULL");

        assertThat(post("/api/delegates/check-in/" + pass.toLowerCase(), owner, null).get("alreadyCheckedIn").asBoolean()).isFalse();
        assertThat(post("/api/delegates/check-in/" + pass, owner, null).get("alreadyCheckedIn").asBoolean()).isTrue();
        call(HttpMethod.POST, "/api/delegates/check-in/NOPE1234", owner, null, 404);

        JsonNode stats = get("/api/delegates/stats?bookingId=" + b, owner);
        assertThat(stats.get("registered").asInt()).isEqualTo(3);
        assertThat(stats.get("checkedIn").asInt()).isEqualTo(1);
        assertThat(stats.get("byType").get("MEDIA").asInt()).isEqualTo(1);
    }
}
