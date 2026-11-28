package in.betteranalytics.venueops.platform;

import in.betteranalytics.venueops.audit.AuditService;
import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.tenancy.Tenant;
import in.betteranalytics.venueops.tenancy.TenantContext;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import in.betteranalytics.venueops.tenancy.TenantRepository;
import in.betteranalytics.venueops.tenancy.TenantStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Better Analytics staff console (role PLATFORM_ADMIN): every venue, its plan and usage. */
@RestController
@RequestMapping("/api/platform")
public class PlatformController {
    private final TenantRepository tenants;
    private final JdbcTemplate jdbc;
    private final AuditService audit;

    public PlatformController(TenantRepository tenants, JdbcTemplate jdbc, AuditService audit) {
        this.tenants = tenants;
        this.jdbc = jdbc;
        this.audit = audit;
    }

    public record TenantRow(UUID id, String slug, String name, TenantPlan plan, TenantStatus status, Instant trialEndsAt,
                            long users, long halls, long bookings, BigDecimal collected, Instant createdAt) {}
    public record PlanRequest(@NotNull TenantPlan plan) {}
    public record StatusRequest(@NotNull TenantStatus status) {}

    @GetMapping("/tenants")
    public List<TenantRow> tenants() {
        Map<UUID, long[]> counts = TenantContext.runAsPlatform(() -> jdbc.query("""
                select t.id,
                       (select count(*) from app_users u where u.tenant_id = t.id and u.active) as users,
                       (select count(*) from halls h where h.tenant_id = t.id and h.active) as halls,
                       (select count(*) from bookings b where b.tenant_id = t.id) as bookings,
                       (select coalesce(sum(p.amount), 0) * 100 from payments p where p.tenant_id = t.id) as paise
                from tenants t
                """, rs -> {
            Map<UUID, long[]> m = new java.util.HashMap<>();
            while (rs.next()) {
                m.put(rs.getObject("id", UUID.class), new long[]{rs.getLong("users"), rs.getLong("halls"), rs.getLong("bookings"), rs.getLong("paise")});
            }
            return m;
        }));
        return tenants.findAll().stream().map(t -> {
            long[] c = counts.getOrDefault(t.getId(), new long[4]);
            return new TenantRow(t.getId(), t.getSlug(), t.getName(), t.getPlan(), t.getStatus(), t.getTrialEndsAt(),
                    c[0], c[1], c[2], BigDecimal.valueOf(c[3], 2), t.getCreatedAt());
        }).collect(Collectors.toList());
    }

    /** No outer transaction: the audit row must be written on a connection stamped with the target tenant. */
    @PatchMapping("/tenants/{id}/plan")
    public TenantRow plan(@PathVariable UUID id, @Valid @RequestBody PlanRequest r) {
        Tenant t = tenants.findById(id).orElseThrow(() -> new NotFoundException("Tenant", id));
        TenantPlan old = t.getPlan();
        t.setPlan(r.plan());
        if (r.plan() != TenantPlan.TRIAL) t.setTrialEndsAt(null);
        t = tenants.save(t);
        TenantContext.runAs(id, () -> audit.record("PLAN_CHANGED", "Tenant", id, old + " -> " + r.plan()));
        return row(t);
    }

    @PatchMapping("/tenants/{id}/status")
    public TenantRow status(@PathVariable UUID id, @Valid @RequestBody StatusRequest r) {
        Tenant t = tenants.findById(id).orElseThrow(() -> new NotFoundException("Tenant", id));
        t.setStatus(r.status());
        t = tenants.save(t);
        TenantContext.runAs(id, () -> audit.record("STATUS_CHANGED", "Tenant", id, r.status().name()));
        return row(t);
    }

    private static TenantRow row(Tenant t) {
        return new TenantRow(t.getId(), t.getSlug(), t.getName(), t.getPlan(), t.getStatus(), t.getTrialEndsAt(),
                0, 0, 0, BigDecimal.ZERO, t.getCreatedAt());
    }
}
