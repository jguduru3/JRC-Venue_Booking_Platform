package in.betteranalytics.venueops.users;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Stand-in until the Identity Platform adapter is wired (see docs/ENTERPRISE_CHECKLIST.md). */
@Component
public class LoggingIdentityProvisioner implements IdentityProvisioner {
    private static final Logger log = LoggerFactory.getLogger(LoggingIdentityProvisioner.class);

    @Override
    public String provision(UUID tenantId, String email, String name, String role) {
        log.info("[identity] provision {} ({}) tenant={} role={}", email, name, tenantId, role);
        return "local-" + UUID.randomUUID();
    }

    @Override
    public void updateRole(String externalUid, UUID tenantId, String role) {
        log.info("[identity] role {} -> {} tenant={}", externalUid, role, tenantId);
    }

    @Override
    public void disable(String externalUid) {
        log.info("[identity] disable {}", externalUid);
    }
}
