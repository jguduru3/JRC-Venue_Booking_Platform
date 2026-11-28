package in.betteranalytics.venueops.it;

import com.fasterxml.jackson.databind.JsonNode;
import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BookingFlowIT extends IntegrationTest {

    @Test
    void confirmingFromEnquiryCreatesScheduleTasksAndMenu() throws Exception {
        TestTenant t = newTenant("bk", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Kalyana Mandapam", 1000, 150000, "A,B");
        String enquiryId = created("/api/enquiries", owner, Map.of("customerName", "Naresh Yadav", "phone", "9876500001",
                "eventType", "Reception", "source", "PHONE")).get("id").asText();

        var body = bookingBody(hallId, TODAY.plusDays(40), "EVENING", 600, "IN_HOUSE");
        body.put("enquiryId", enquiryId);
        JsonNode b = created("/api/bookings", owner, body);
        String bookingId = b.get("id").asText();
        assertThat(b.get("reference").asText()).isEqualTo("BK-00001");
        // Evening = half-day: rent 150000 x 60% = 90000; services 600*800 = 480000, 8% off = 38400
        // -> taxable 531600, GST 95688, total 627288
        assertThat(new BigDecimal(b.get("total").asText())).isEqualByComparingTo("627288.00");

        assertThat(get("/api/enquiries/" + enquiryId, owner).get("stage").asText()).isEqualTo("WON");

        JsonNode sheet = get("/api/bookings/" + bookingId, owner);
        JsonNode lines = sheet.get("dues").get("lines");
        assertThat(lines).hasSize(3);
        BigDecimal sum = BigDecimal.ZERO;
        for (JsonNode l : lines) sum = sum.add(new BigDecimal(l.get("amount").asText()));
        assertThat(sum).isEqualByComparingTo("627288.00");
        assertThat(sheet.get("dues").get("nextDue").get("seq").asInt()).isEqualTo(1);

        assertThat(get("/api/vendors/tasks?bookingId=" + bookingId, owner)).hasSize(4);
        JsonNode menu = post("/api/catering/menus", owner, Map.of("bookingId", bookingId));
        assertThat(menu.get("headcount").asInt()).isEqualTo(600);
        assertThat(new BigDecimal(menu.get("pricePerPlate").asText())).isEqualByComparingTo("800");
    }

    @Test
    void clashesAreDetectedButSectionsAndSlotsCanShare() throws Exception {
        TestTenant t = newTenant("clash", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Mandapam", 1000, 150000, "A,B");
        LocalDate d = TODAY.plusDays(30);

        var a = bookingBody(hallId, d, "FULL_DAY", 400, "CUSTOM");
        a.put("sectionCode", "A");
        created("/api/bookings", owner, a);

        var b = bookingBody(hallId, d, "FULL_DAY", 400, "CUSTOM");
        b.put("sectionCode", "B");
        created("/api/bookings", owner, b);

        JsonNode err = call(HttpMethod.POST, "/api/bookings", owner, bookingBody(hallId, d, "EVENING", 400, "CUSTOM"), 409);
        assertThat(err.get("code").asText()).isEqualTo("DATE_CLASH");

        String lawn = hall(owner, "Lawn", 2000, 250000, null);
        book(owner, lawn, d, "MORNING", 300, "CUSTOM");
        book(owner, lawn, d, "EVENING", 300, "CUSTOM");
        call(HttpMethod.POST, "/api/bookings", owner, bookingBody(lawn, d, "FULL_DAY", 300, "CUSTOM"), 409);

        JsonNode day = get("/api/halls/availability?date=" + d, owner);
        assertThat(day).hasSize(2);
        assertThat(day.get(0).get("free").asBoolean()).isFalse();
    }

    @Test
    void setupDaysAndBlocksCountAsOccupied() throws Exception {
        TestTenant t = newTenant("setup", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Lawn", 2000, 250000, null);
        LocalDate d = TODAY.plusDays(20);

        var withSetup = bookingBody(hallId, d, "FULL_DAY", 500, "CUSTOM");
        withSetup.put("setupDays", 1);
        created("/api/bookings", owner, withSetup);
        call(HttpMethod.POST, "/api/bookings", owner, bookingBody(hallId, d.minusDays(1), "MORNING", 100, "CUSTOM"), 409);

        created("/api/halls/" + hallId + "/blocks", owner, Map.of("date", d.plusDays(5).toString(), "slot", "FULL_DAY", "reason", "Repainting"));
        call(HttpMethod.POST, "/api/bookings", owner, bookingBody(hallId, d.plusDays(5), "EVENING", 100, "CUSTOM"), 409);
    }

    @Test
    void capacityPastDatesAndSectionsValidated() throws Exception {
        TestTenant t = newTenant("cap", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Mandapam", 1000, 150000, "A,B");
        assertThat(call(HttpMethod.POST, "/api/bookings", owner, bookingBody(hallId, TODAY.plusDays(10), "FULL_DAY", 1200, "CUSTOM"), 409)
                .get("code").asText()).isEqualTo("OVER_CAPACITY");
        var half = bookingBody(hallId, TODAY.plusDays(10), "FULL_DAY", 600, "CUSTOM");
        half.put("sectionCode", "A");
        assertThat(call(HttpMethod.POST, "/api/bookings", owner, half, 409).get("code").asText()).isEqualTo("OVER_CAPACITY");
        assertThat(call(HttpMethod.POST, "/api/bookings", owner, bookingBody(hallId, TODAY.minusDays(1), "FULL_DAY", 100, "CUSTOM"), 409)
                .get("code").asText()).isEqualTo("DATE_IN_PAST");
        var badSection = bookingBody(hallId, TODAY.plusDays(10), "FULL_DAY", 100, "CUSTOM");
        badSection.put("sectionCode", "Z");
        call(HttpMethod.POST, "/api/bookings", owner, badSection, 400);
    }

    @Test
    void cancellationAppliesRefundPolicyAndFreesTheDate() throws Exception {
        TestTenant t = newTenant("cxl", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Banquet", 300, 60000, null);
        LocalDate d = TODAY.plusDays(70);
        JsonNode b = book(owner, hallId, d, "FULL_DAY", 200, "CUSTOM");
        String id = b.get("id").asText();
        created("/api/bookings/" + id + "/payments", owner, Map.of("amount", 100000, "mode", "UPI", "reference", "UPI-CXL-1"));

        call(HttpMethod.POST, "/api/bookings/" + id + "/cancel", token(t, "COORDINATOR"), Map.of("reason", "x"), 403);
        JsonNode c = post("/api/bookings/" + id + "/cancel", owner, Map.of("reason", "Family emergency"));
        assertThat(c.get("status").asText()).isEqualTo("CANCELLED");
        assertThat(new BigDecimal(c.get("refundAmount").asText())).isEqualByComparingTo("90000.00"); // 70 days out: 90% tier (default policy)
        call(HttpMethod.POST, "/api/bookings/" + id + "/cancel", owner, Map.of("reason", "again"), 409);

        book(owner, hallId, d, "FULL_DAY", 200, "CUSTOM");
    }

    @Test
    void estimateIsComputedByTheServerAndMatchesTheBookingItBecomes() throws Exception {
        TestTenant t = newTenant("price", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String coord = token(t, "COORDINATOR");
        String hallId = hall(owner, "Mandapam", 1000, 150000, "A,B");
        LocalDate d = TODAY.plusDays(45);
        Map<String, Object> req = new java.util.HashMap<>(bookingBody(hallId, d, "EVENING", 400, "CUSTOM"));
        req.put("sectionCode", "A");
        req.put("setupDays", 1);

        JsonNode est = post("/api/bookings/estimate", coord, req);
        // Section A evening: 150000 x 55% x 60% = 49500; setup day 150000 x 55% x 50% = 41250 -> 41300
        assertThat(new BigDecimal(est.get("pricing").get("hallRent").asText())).isEqualByComparingTo("90800.00");
        assertThat(est.get("schedule")).hasSize(3);
        BigDecimal scheduled = BigDecimal.ZERO;
        for (JsonNode s : est.get("schedule")) scheduled = scheduled.add(new BigDecimal(s.get("amount").asText()));
        assertThat(scheduled).isEqualByComparingTo(est.get("pricing").get("total").asText());
        assertThat(est.get("clashes")).isEmpty();
        assertThat(est.get("capacity").asInt()).isEqualTo(500);

        JsonNode booked = created("/api/bookings", coord, req);
        assertThat(new BigDecimal(booked.get("total").asText())).isEqualByComparingTo(est.get("pricing").get("total").asText());

        JsonNode again = post("/api/bookings/estimate", coord, req);
        assertThat(again.get("clashes")).hasSize(1);
        assertThat(again.get("clashes").get(0).get("label").asText()).contains("Test Customer");
    }

    @Test
    void estimateRejectsUnknownSectionAndIsForSalesRolesOnly() throws Exception {
        TestTenant t = newTenant("price2", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Lawn", 2000, 250000, null);
        Map<String, Object> req = new java.util.HashMap<>(bookingBody(hallId, TODAY.plusDays(10), "FULL_DAY", 100, "CUSTOM"));
        call(HttpMethod.POST, "/api/bookings/estimate", token(t, "ACCOUNTS"), req, 403);
        req.put("sectionCode", "Z");
        call(HttpMethod.POST, "/api/bookings/estimate", owner, req, 400);
    }
}
