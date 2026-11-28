package in.betteranalytics.venueops.it;

import com.fasterxml.jackson.databind.JsonNode;
import in.betteranalytics.venueops.security.DevTokenController;
import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Calendar privacy and date-block rules from the approved UI permission matrix:
 * customers never see the staff calendar; only the owner may block over a confirmed event;
 * a manager may remove only the blocks they created.
 */
class HallSecurityIT extends IntegrationTest {

    private String staff(TestTenant t, String role, String email) {
        return devTokens.issue(new DevTokenController.TokenRequest(t.slug(), role, email, email, null));
    }

    @Test
    void customerCannotReadStaffCalendarOrHalls() throws Exception {
        TestTenant t = newTenant("cal", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Lawn", 500, 100000, null);
        String bookingId = book(owner, hallId, TODAY.plusDays(20), "FULL_DAY", 200, "CUSTOM").get("id").asText();
        String customer = customerToken(t, bookingId);

        call(HttpMethod.GET, "/api/halls/availability?date=" + TODAY.plusDays(20), customer, null, 403);
        call(HttpMethod.GET, "/api/halls", customer, null, 403);
    }

    @Test
    void managerCannotBlockOverConfirmedEventButOwnerCan() throws Exception {
        TestTenant t = newTenant("blk", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Lawn", 500, 100000, null);
        book(owner, hallId, TODAY.plusDays(10), "FULL_DAY", 200, "CUSTOM");
        Map<String, Object> block = Map.of("date", TODAY.plusDays(10).toString(), "slot", "FULL_DAY", "reason", "Maintenance");

        JsonNode refused = call(HttpMethod.POST, "/api/halls/" + hallId + "/blocks", token(t, "MANAGER"), block, 409);
        assertThat(refused.get("code").asText()).isEqualTo("BLOCK_OVER_CONFIRMED_EVENT");

        call(HttpMethod.POST, "/api/halls/" + hallId + "/blocks", owner, block, 201);
    }

    @Test
    void managerCanBlockFreeDate() throws Exception {
        TestTenant t = newTenant("blkfree", TenantPlan.PROFESSIONAL);
        String hallId = hall(token(t, "OWNER"), "Lawn", 500, 100000, null);
        call(HttpMethod.POST, "/api/halls/" + hallId + "/blocks", token(t, "MANAGER"),
                Map.of("date", TODAY.plusDays(5).toString(), "slot", "MORNING"), 201);
    }

    @Test
    void managerRemovesOnlyOwnBlocksOwnerRemovesAny() throws Exception {
        TestTenant t = newTenant("unblk", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Lawn", 500, 100000, null);
        String managerA = staff(t, "MANAGER", "a@" + t.slug() + ".example");
        String managerB = staff(t, "MANAGER", "b@" + t.slug() + ".example");

        String b1 = created("/api/halls/" + hallId + "/blocks", managerA,
                Map.of("date", TODAY.plusDays(3).toString(), "slot", "FULL_DAY")).get("id").asText();
        String b2 = created("/api/halls/" + hallId + "/blocks", managerA,
                Map.of("date", TODAY.plusDays(4).toString(), "slot", "FULL_DAY")).get("id").asText();

        call(HttpMethod.DELETE, "/api/halls/blocks/" + b1, managerB, null, 403);
        call(HttpMethod.DELETE, "/api/halls/blocks/" + b1, managerA, null, 204);
        call(HttpMethod.DELETE, "/api/halls/blocks/" + b2, owner, null, 204);
    }
}
