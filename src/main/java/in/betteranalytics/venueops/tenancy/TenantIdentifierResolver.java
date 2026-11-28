package in.betteranalytics.venueops.tenancy;

import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/** Tells Hibernate which tenant's rows to read and write (drives @TenantId). */
@Component
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<Object>, HibernatePropertiesCustomizer {

    @Override
    public Object resolveCurrentTenantIdentifier() {
        UUID t = TenantContext.current();
        return t != null ? t : TenantContext.NONE;
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }

    @Override
    public void customize(Map<String, Object> hibernateProperties) {
        hibernateProperties.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}
