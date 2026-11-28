package in.betteranalytics.venueops.settings;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** The stored rules of one venue (at most one row per tenant). */
@Entity
@Table(name = "venue_policies")
public class VenuePolicyRecord extends TenantScopedEntity {
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private VenuePolicy rules;

    protected VenuePolicyRecord() {}

    public VenuePolicyRecord(VenuePolicy rules) {
        this.rules = rules;
    }

    public VenuePolicy getRules() { return rules; }
    public void setRules(VenuePolicy rules) { this.rules = rules; }
}
