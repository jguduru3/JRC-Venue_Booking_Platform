package in.betteranalytics.venueops.it;

import com.fasterxml.jackson.databind.JsonNode;
import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PlatformAndUsersIT extends IntegrationTest {

    @Test
    void selfServeSignupCreatesTrialTenant() throws Exception {
        String slug = "signup-" + UUID.randomUUID().toString().substring(0, 6);
        JsonNode r = call(HttpMethod.POST, "/api/public/signup", null, Map.of("venueName", "Sri Sai Gardens", "slug", slug,
                "ownerName", "Ramesh", "ownerEmail", "ramesh@" + slug + ".example", "stateCode", "36"), 201);
        assertThat(r.get("plan").asText()).isEqualTo("TRIAL");
        assertThat(call(HttpMethod.POST, "/api/public/signup", null, Map.of("venueName", "Dup", "slug", slug,
                "ownerName", "X", "ownerEmail", "x@x.example"), 409).get("code").asText()).isEqualTo("SLUG_TAKEN");
        call(HttpMethod.POST, "/api/public/signup", null, Map.of("venueName", "Bad", "slug", "admin",
                "ownerName", "X", "ownerEmail", "x@x.example"), 400);
        call(HttpMethod.POST, "/api/public/signup", null, Map.of("venueName", "Bad", "slug", "Has Spaces",
                "ownerName", "X", "ownerEmail", "x@x.example"), 400);
    }

    @Test
    void platformConsoleListsChangesPlansAndImpersonates() throws Exception {
        TestTenant t = newTenant("plat", TenantPlan.TRIAL);
        String owner = token(t, "OWNER");
        hall(owner, "Lawn", 500, 100000, null);
        String admin = platformToken();

        JsonNode list = get("/api/platform/tenants", admin);
        JsonNode row = null;
        for (JsonNode n : list) if (n.get("slug").asText().equals(t.slug())) row = n;
        assertThat(row).isNotNull();
        assertThat(row.get("halls").asInt()).isEqualTo(1);
        assertThat(row.get("users").asInt()).isEqualTo(1);

        assertThat(call(HttpMethod.PATCH, "/api/platform/tenants/" + t.id() + "/plan", admin, Map.of("plan", "ENTERPRISE"), 200)
                .get("plan").asText()).isEqualTo("ENTERPRISE");
        clock.advance(Duration.ofDays(30)); // trial end no longer applies
        call(HttpMethod.GET, "/api/halls", owner, null, 200);

        JsonNode asTenant = call(HttpMethod.GET, "/api/halls", admin, null, 200, Map.of("X-Tenant-ID", t.id().toString()));
        assertThat(asTenant).hasSize(1);
        // tenant staff cannot impersonate
        TestTenant other = newTenant("plat2", TenantPlan.PROFESSIONAL);
        assertThat(call(HttpMethod.GET, "/api/halls", token(other, "OWNER"), null, 200, Map.of("X-Tenant-ID", t.id().toString()))).isEmpty();
    }

    @Test
    void usersPlanLimitsRolesAndAudit() throws Exception {
        TestTenant t = newTenant("users", TenantPlan.TRIAL); // 5 users incl. owner
        String owner = token(t, "OWNER");
        String u1 = null;
        for (int i = 1; i <= 4; i++) {
            JsonNode u = created("/api/users", owner, Map.of("email", "staff" + i + "@" + t.slug() + ".example", "name", "Staff " + i, "role", "COORDINATOR"));
            if (i == 1) u1 = u.get("id").asText();
        }
        assertThat(call(HttpMethod.POST, "/api/users", owner, Map.of("email", "staff5@x.example", "name", "S5", "role", "COORDINATOR"), 409)
                .get("code").asText()).isEqualTo("PLAN_LIMIT_USERS");
        call(HttpMethod.POST, "/api/users", owner, Map.of("email", "staff1@" + t.slug() + ".example", "name", "Dup", "role", "MANAGER"), 409);
        call(HttpMethod.POST, "/api/users", owner, Map.of("email", "c@x.example", "name", "C", "role", "CUSTOMER"), 400);
        call(HttpMethod.POST, "/api/users", token(t, "MANAGER"), Map.of("email", "m@x.example", "name", "M", "role", "COORDINATOR"), 403);

        assertThat(call(HttpMethod.PATCH, "/api/users/" + u1 + "/role", owner, Map.of("role", "MANAGER"), 200).get("role").asText()).isEqualTo("MANAGER");
        call(HttpMethod.DELETE, "/api/users/" + u1, owner, null, 204);
        assertThat(get("/api/users", owner)).hasSize(5);

        String audit = get("/api/audit", owner).toString();
        assertThat(audit).contains("TENANT_CREATED", "USER_INVITED", "USER_ROLE_CHANGED", "USER_DEACTIVATED");

        // hall limit on trial = 3
        for (int i = 0; i < 3; i++) hall(owner, "H" + i, 100, 1000, null);
        assertThat(call(HttpMethod.POST, "/api/halls", owner, Map.of("name", "H4", "capacity", 100, "baseRent", 1000), 409)
                .get("code").asText()).isEqualTo("PLAN_LIMIT_HALLS");
    }

    @Test
    void dailyJobRemindsOverdueInstalments() throws Exception {
        call(HttpMethod.POST, "/internal/jobs/daily", null, null, 401);
        call(HttpMethod.POST, "/internal/jobs/daily", null, null, 401, Map.of("X-Jobs-Token", "wrong"));

        TestTenant t = newTenant("job", TenantPlan.PROFESSIONAL);
        String owner = token(t, "OWNER");
        String hallId = hall(owner, "Banquet", 300, 60000, null);
        book(owner, hallId, TODAY.plusDays(60), "FULL_DAY", 100, "CUSTOM");
        clock.advance(Duration.ofDays(2)); // advance is now overdue
        JsonNode r = call(HttpMethod.POST, "/internal/jobs/daily", null, null, 200, Map.of("X-Jobs-Token", "test-jobs-token"));
        assertThat(r.get(t.slug()).get("paymentReminders").asInt()).isEqualTo(1);
    }
}
