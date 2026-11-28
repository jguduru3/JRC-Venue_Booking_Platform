package in.betteranalytics.venueops.publicapi;

import in.betteranalytics.venueops.audit.AuditService;
import in.betteranalytics.venueops.common.BusinessException;
import in.betteranalytics.venueops.security.Roles;
import in.betteranalytics.venueops.tenancy.Tenant;
import in.betteranalytics.venueops.tenancy.TenantContext;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import in.betteranalytics.venueops.tenancy.TenantRepository;
import in.betteranalytics.venueops.users.AppUser;
import in.betteranalytics.venueops.users.AppUserRepository;
import in.betteranalytics.venueops.users.IdentityProvisioner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Self-serve signup: creates the tenant (14-day trial) and its OWNER account.
 * Two transactions on purpose: tenant-scoped inserts must run on a connection stamped with the new tenant.
 */
@Service
public class OnboardingService {
    static final Pattern SLUG = Pattern.compile("^[a-z0-9](?:[a-z0-9-]{1,38}[a-z0-9])$");
    static final Set<String> RESERVED = Set.of("www", "api", "admin", "app", "platform", "status", "help", "support");

    private final TenantRepository tenants;
    private final AppUserRepository users;
    private final IdentityProvisioner identity;
    private final AuditService audit;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public OnboardingService(TenantRepository tenants, AppUserRepository users, IdentityProvisioner identity,
                             AuditService audit, PlatformTransactionManager txm, Clock clock) {
        this.tenants = tenants;
        this.users = users;
        this.identity = identity;
        this.audit = audit;
        this.tx = new TransactionTemplate(txm);
        this.clock = clock;
    }

    public record Signup(String venueName, String slug, String ownerName, String ownerEmail, String phone,
                         String stateCode, String gstin, TenantPlan plan) {}

    public Tenant signup(Signup s) {
        String slug = s.slug().trim().toLowerCase();
        if (!SLUG.matcher(slug).matches() || RESERVED.contains(slug)) {
            throw new IllegalArgumentException("Slug must be 3-40 lowercase letters, digits or hyphens");
        }
        Tenant tenant = tx.execute(st -> {
            if (tenants.existsBySlug(slug)) throw new BusinessException("SLUG_TAKEN", "That venue address is taken");
            byte[] secret = new byte[24];
            random.nextBytes(secret);
            Tenant t = new Tenant(slug, s.venueName(), s.ownerEmail().toLowerCase(), HexFormat.of().formatHex(secret));
            t.setPhone(s.phone());
            t.setGstin(s.gstin());
            if (s.stateCode() != null && s.stateCode().matches("\\d{2}")) t.setStateCode(s.stateCode());
            t.setPlan(s.plan() == null ? TenantPlan.TRIAL : s.plan());
            if (t.getPlan() == TenantPlan.TRIAL) t.setTrialEndsAt(clock.instant().plus(Duration.ofDays(14)));
            return tenants.save(t);
        });
        UUID tenantId = tenant.getId();
        TenantContext.runAs(tenantId, () -> tx.executeWithoutResult(st -> {
            AppUser owner = new AppUser(s.ownerEmail(), s.ownerName(), s.phone(), Roles.OWNER);
            owner.setExternalUid(identity.provision(tenantId, owner.getEmail(), s.ownerName(), Roles.OWNER));
            users.save(owner);
            audit.record("TENANT_CREATED", "Tenant", tenantId, s.venueName() + " plan " + tenant.getPlan());
        }));
        return tenant;
    }
}
