package in.betteranalytics.venueops.it;

import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.util.Map;

class SecurityIT extends IntegrationTest {

    @Test
    void anonymousCallsAreRejected() throws Exception {
        call(HttpMethod.GET, "/api/enquiries", null, null, 401);
        call(HttpMethod.GET, "/api/enquiries", "not-a-jwt", null, 401);
    }

    @Test
    void healthAndPlansArePublic() throws Exception {
        call(HttpMethod.GET, "/actuator/health", null, null, 200);
        call(HttpMethod.GET, "/api/public/plans", null, null, 200);
    }

    @Test
    void rolesAreEnforced() throws Exception {
        TestTenant t = newTenant("sec", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Lawn", 500, 100000, null);

        call(HttpMethod.PATCH, "/api/halls/" + hallId, token(t, "COORDINATOR"), Map.of("baseRent", 1), 403);
        call(HttpMethod.PATCH, "/api/halls/" + hallId, token(t, "MANAGER"), Map.of("baseRent", 1), 403);
        call(HttpMethod.PATCH, "/api/halls/" + hallId, owner, Map.of("baseRent", 120000), 200);
        call(HttpMethod.GET, "/api/enquiries", token(t, "VALET"), null, 403);
        call(HttpMethod.GET, "/api/enquiries", token(t, "CUSTOMER"), null, 403);
        call(HttpMethod.GET, "/api/platform/tenants", owner, null, 403);
        call(HttpMethod.GET, "/api/reports/monthly", token(t, "MANAGER"), null, 403);
        call(HttpMethod.GET, "/api/audit", token(t, "MANAGER"), null, 403);
    }

    @Test
    void suspendedTenantIsLockedOut() throws Exception {
        TestTenant t = newTenant("susp", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        call(HttpMethod.GET, "/api/halls", owner, null, 200);
        call(HttpMethod.PATCH, "/api/platform/tenants/" + t.id() + "/status", platformToken(), Map.of("status", "SUSPENDED"), 200);
        call(HttpMethod.GET, "/api/halls", owner, null, 402);
    }

    @Test
    void expiredTrialIsLockedOut() throws Exception {
        TestTenant t = newTenant("trial", TenantPlan.TRIAL);
        String owner = token(t, "OWNER");
        call(HttpMethod.GET, "/api/halls", owner, null, 200);
        clock.advance(java.time.Duration.ofDays(15));
        call(HttpMethod.GET, "/api/halls", owner, null, 402);
    }
}
