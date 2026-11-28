package in.truerenewables.venueops.tenancy;

import in.truerenewables.venueops.common.BusinessException;
import in.truerenewables.venueops.common.NotFoundException;
import org.springframework.stereotype.Component;

/** Convenience access to the current tenant's record and plan limits. */
@Component
public class CurrentTenant {
    private final TenantRepository tenants;

    public CurrentTenant(TenantRepository tenants) {
        this.tenants = tenants;
    }

    public Tenant get() {
        return tenants.findById(TenantContext.require())
                .orElseThrow(() -> new NotFoundException("Tenant", TenantContext.current()));
    }

    public void requireConventionModules() {
        if (!get().getPlan().conventionModules) {
            throw new BusinessException("PLAN_UPGRADE_REQUIRED",
                    "Convention modules (expo, delegates, quotations) need the Professional plan or above.");
        }
    }
}
