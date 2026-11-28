package in.betteranalytics.venueops.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import in.betteranalytics.venueops.common.AppClock;
import in.betteranalytics.venueops.publicapi.OnboardingService;
import in.betteranalytics.venueops.security.DevTokenController;
import in.betteranalytics.venueops.tenancy.Tenant;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Boots the whole application against a real PostgreSQL 16 (Testcontainers).
 * The app connects as non-superuser app_user, so RLS is enforced exactly as in production.
 * Business "today" is fixed at 2026-11-20 10:00 IST and can be moved with {@link #clock}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegrationTest.ClockConfig.class)
public abstract class IntegrationTest {

    public static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    /**
     * Default: a throwaway Testcontainers PostgreSQL (needs Docker).
     * Without Docker, point the suite at an existing PostgreSQL 16 database instead:
     * VENUEOPS_TEST_DB_URL (jdbc url of a dedicated, disposable test database),
     * VENUEOPS_TEST_DB_OWNER / VENUEOPS_TEST_DB_OWNER_PASSWORD (Flyway owner role).
     * The runtime role is always app_user/app_password (non-superuser, NOBYPASSRLS).
     */
    static final String EXTERNAL_URL = System.getenv("VENUEOPS_TEST_DB_URL");

    static final PostgreSQLContainer<?> POSTGRES = EXTERNAL_URL != null ? null
            : new PostgreSQLContainer<>("postgres:16-alpine").withInitScript("db/test-init.sql");

    static {
        if (POSTGRES != null) POSTGRES.start();
    }

    @DynamicPropertySource
    static void db(DynamicPropertyRegistry r) {
        if (POSTGRES == null) {
            r.add("spring.datasource.url", () -> EXTERNAL_URL);
            r.add("spring.flyway.url", () -> EXTERNAL_URL);
            r.add("spring.flyway.user", () -> System.getenv().getOrDefault("VENUEOPS_TEST_DB_OWNER", "venueops"));
            r.add("spring.flyway.password", () -> System.getenv().getOrDefault("VENUEOPS_TEST_DB_OWNER_PASSWORD", "venueops"));
        } else {
            r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
            r.add("spring.flyway.url", POSTGRES::getJdbcUrl);
            r.add("spring.flyway.user", POSTGRES::getUsername);
            r.add("spring.flyway.password", POSTGRES::getPassword);
        }
        r.add("spring.datasource.username", () -> "app_user");
        r.add("spring.datasource.password", () -> "app_password");
    }

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(startInstant(), AppClock.IST);
        }
    }

    static java.time.Instant startInstant() {
        return LocalDateTime.of(TODAY, java.time.LocalTime.of(10, 0)).atZone(AppClock.IST).toInstant();
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected OnboardingService onboarding;
    @Autowired protected DevTokenController devTokens;
    @Autowired protected MutableClock clock;

    @BeforeEach
    void resetClock() {
        clock.set(startInstant());
    }

    // ---------- tenants & tokens ----------

    public record TestTenant(UUID id, String slug) {}

    protected TestTenant newTenant(String prefix, TenantPlan plan) {
        String slug = prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
        Tenant t = onboarding.signup(new OnboardingService.Signup(prefix + " Venue", slug, "Owner " + prefix,
                "owner@" + slug + ".example", "9848000000", "36", null, plan));
        return new TestTenant(t.getId(), slug);
    }

    protected String token(TestTenant t, String role) {
        return devTokens.issue(new DevTokenController.TokenRequest(t.slug(), role, role + " user", role.toLowerCase() + "@" + t.slug() + ".example", null));
    }

    protected String customerToken(TestTenant t, String bookingId) {
        return devTokens.issue(new DevTokenController.TokenRequest(t.slug(), "CUSTOMER", "Customer", "cust@" + t.slug() + ".example", bookingId));
    }

    protected String platformToken() {
        return devTokens.issue(new DevTokenController.TokenRequest(null, "PLATFORM_ADMIN", "Platform", "ops@betteranalytics.example", null));
    }

    // ---------- HTTP helpers ----------

    protected JsonNode call(HttpMethod method, String path, String token, Object body, int expectedStatus) throws Exception {
        return call(method, path, token, body, expectedStatus, Map.of());
    }

    protected JsonNode call(HttpMethod method, String path, String token, Object body, int expectedStatus,
                            Map<String, String> headers) throws Exception {
        MockHttpServletRequestBuilder req = request(method, path).contentType(MediaType.APPLICATION_JSON);
        if (token != null) req.header("Authorization", "Bearer " + token);
        headers.forEach(req::header);
        if (body != null) req.content(body instanceof String s ? s : json.writeValueAsString(body));
        MvcResult res = mvc.perform(req).andExpect(status().is(expectedStatus)).andReturn();
        String content = res.getResponse().getContentAsString();
        return content.isBlank() ? json.nullNode() : json.readTree(content);
    }

    protected JsonNode get(String path, String token) throws Exception {
        return call(HttpMethod.GET, path, token, null, 200);
    }

    protected JsonNode post(String path, String token, Object body) throws Exception {
        return call(HttpMethod.POST, path, token, body, 200);
    }

    protected JsonNode created(String path, String token, Object body) throws Exception {
        return call(HttpMethod.POST, path, token, body, 201);
    }

    // ---------- domain helpers ----------

    protected String hall(String ownerToken, String name, int capacity, long rent, String sections) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>(Map.of("name", name, "capacity", capacity, "baseRent", rent));
        if (sections != null) body.put("sectionCodes", sections);
        return created("/api/halls", ownerToken, body).get("id").asText();
    }

    protected Map<String, Object> bookingBody(String hallId, LocalDate date, String slot, int guests, String pkg) {
        Map<String, Object> b = new java.util.HashMap<>();
        b.put("customerName", "Test Customer");
        b.put("customerPhone", "9876543210");
        b.put("eventType", "Wedding");
        b.put("hallId", hallId);
        b.put("slot", slot);
        b.put("startDate", date.toString());
        b.put("days", 1);
        b.put("setupDays", 0);
        b.put("teardownDays", 0);
        b.put("guests", guests);
        b.put("packageType", pkg);
        b.put("lineItems", java.util.List.of(
                Map.of("code", "CATERING", "description", "Veg menu", "quantity", guests, "unitPrice", 800)));
        return b;
    }

    protected JsonNode book(String token, String hallId, LocalDate date, String slot, int guests, String pkg) throws Exception {
        return created("/api/bookings", token, bookingBody(hallId, date, slot, guests, pkg));
    }
}
