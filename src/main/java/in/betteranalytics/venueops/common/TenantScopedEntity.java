package in.betteranalytics.venueops.common;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.annotations.TenantId;

import java.util.UUID;

/**
 * Every business row belongs to exactly one tenant (venue).
 * Hibernate fills tenant_id on insert and adds "tenant_id = :current" to every query;
 * PostgreSQL row-level security enforces the same rule a second time in the database.
 */
@MappedSuperclass
public abstract class TenantScopedEntity extends BaseEntity {

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    public UUID getTenantId() { return tenantId; }
}
