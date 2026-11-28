package in.betteranalytics.venueops.it;

import in.betteranalytics.venueops.support.IntegrationTest;
import in.betteranalytics.venueops.tenancy.TenantContext;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The most important property of the platform: one venue can never see another venue's data. */
class TenantIsolationIT extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    @Test
    void appConnectsAsRestrictedRole() {
        Map<String, Object> r = jdbc.queryForMap(
                "select current_user as u, rolsuper, rolbypassrls from pg_roles where rolname = current_user");
        assertThat(r.get("u")).isEqualTo("app_user");
        assertThat(r.get("rolsuper")).isEqualTo(false);
        assertThat(r.get("rolbypassrls")).isEqualTo(false);
    }

    @Test
    void apiNeverReturnsAnotherTenantsRows() throws Exception {
        TestTenant a = newTenant("iso-a", TenantPlan.PROFESSIONAL);
        TestTenant b = newTenant("iso-b", TenantPlan.PROFESSIONAL);
        String aOwner = token(a, "OWNER");
        String bOwner = token(b, "OWNER");

        hall(aOwner, "A Lawn", 500, 100000, null);
        String enquiryId = created("/api/enquiries", aOwner, Map.of("customerName", "Secret Client", "phone", "9876500000",
                "eventType", "Wedding", "source", "PHONE")).get("id").asText();

        assertThat(get("/api/enquiries", bOwner)).isEmpty();
        assertThat(get("/api/halls", bOwner)).isEmpty();
        call(HttpMethod.GET, "/api/enquiries/" + enquiryId, bOwner, null, 404);
        call(HttpMethod.POST, "/api/enquiries/" + enquiryId + "/calls", bOwner, Map.of("note", "x"), 404);
        assertThat(get("/api/enquiries", aOwner)).hasSize(1);
    }

    @Test
    void databaseRowLevelSecurityBlocksCrossTenantReadsAndWrites() {
        TestTenant a = newTenant("rls-a", TenantPlan.PROFESSIONAL);
        TestTenant b = newTenant("rls-b", TenantPlan.PROFESSIONAL);
        TenantContext.runAs(a.id(), () -> jdbc.update(
                "insert into halls (id, tenant_id, name, capacity, base_rent) values (gen_random_uuid(), ?, 'Raw', 10, 1)", a.id()));

        Integer seenByA = TenantContext.runAs(a.id(), () -> jdbc.queryForObject("select count(*) from halls", Integer.class));
        Integer seenByB = TenantContext.runAs(b.id(), () -> jdbc.queryForObject("select count(*) from halls", Integer.class));
        Integer seenByNobody = jdbc.queryForObject("select count(*) from halls", Integer.class);
        assertThat(seenByA).isEqualTo(1);
        assertThat(seenByB).isZero();
        assertThat(seenByNobody).isZero();

        // B cannot write a row stamped with A's tenant id, even with raw SQL.
        assertThatThrownBy(() -> TenantContext.runAs(b.id(), () -> jdbc.update(
                "insert into halls (id, tenant_id, name, capacity, base_rent) values (gen_random_uuid(), ?, 'Evil', 10, 1)", a.id())))
                // Spring maps SQLState 42501 to BadSqlGrammarException; the PostgreSQL reason is on the root cause.
                .rootCause().hasMessageContaining("violates row-level security policy");
        // ...and cannot update or delete A's rows.
        int updated = TenantContext.runAs(b.id(), () -> jdbc.update("update halls set name = 'pwned'"));
        assertThat(updated).isZero();
    }

    @Test
    void platformBypassSeesAllTenants() {
        TestTenant a = newTenant("byp-a", TenantPlan.PROFESSIONAL);
        Integer n = TenantContext.runAsPlatform(() -> jdbc.queryForObject(
                "select count(*) from app_users where tenant_id = ?", Integer.class, a.id()));
        assertThat(n).isEqualTo(1);
    }
}
