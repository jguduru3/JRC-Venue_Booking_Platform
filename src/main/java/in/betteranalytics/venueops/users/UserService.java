package in.betteranalytics.venueops.users;

import in.betteranalytics.venueops.audit.AuditService;
import in.betteranalytics.venueops.common.BusinessException;
import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.security.Roles;
import in.betteranalytics.venueops.tenancy.CurrentTenant;
import in.betteranalytics.venueops.tenancy.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class UserService {
    private final AppUserRepository users;
    private final IdentityProvisioner identity;
    private final CurrentTenant currentTenant;
    private final AuditService audit;

    public UserService(AppUserRepository users, IdentityProvisioner identity, CurrentTenant currentTenant, AuditService audit) {
        this.users = users;
        this.identity = identity;
        this.currentTenant = currentTenant;
        this.audit = audit;
    }

    @Transactional
    public AppUser invite(String email, String name, String phone, String role) {
        if (!Roles.isKnown(role) || Roles.CUSTOMER.equals(role)) {
            throw new IllegalArgumentException("Unknown staff role: " + role);
        }
        if (users.findByEmail(email.toLowerCase()).isPresent()) {
            throw new BusinessException("USER_EXISTS", "A user with this email already exists");
        }
        int max = currentTenant.get().getPlan().maxUsers;
        if (users.countByActiveTrue() >= max) {
            throw new BusinessException("PLAN_LIMIT_USERS", "Your plan allows " + max + " users. Upgrade to add more.");
        }
        AppUser u = new AppUser(email, name, phone, role);
        u.setExternalUid(identity.provision(TenantContext.require(), u.getEmail(), name, role));
        users.save(u);
        audit.record("USER_INVITED", "AppUser", u.getId(), email + " as " + role);
        return u;
    }

    @Transactional
    public AppUser changeRole(UUID id, String role) {
        if (!Roles.isKnown(role) || Roles.CUSTOMER.equals(role)) throw new IllegalArgumentException("Unknown role " + role);
        AppUser u = users.findById(id).orElseThrow(() -> new NotFoundException("User", id));
        String old = u.getRole();
        u.setRole(role);
        identity.updateRole(u.getExternalUid(), TenantContext.require(), role);
        audit.record("USER_ROLE_CHANGED", "AppUser", id, old + " -> " + role);
        return u;
    }

    @Transactional
    public void deactivate(UUID id) {
        AppUser u = users.findById(id).orElseThrow(() -> new NotFoundException("User", id));
        u.setActive(false);
        identity.disable(u.getExternalUid());
        audit.record("USER_DEACTIVATED", "AppUser", id, u.getEmail());
    }

    @Transactional(readOnly = true)
    public List<AppUser> list() {
        return users.findAllByOrderByNameAsc();
    }
}
