package in.betteranalytics.venueops.tenancy;

import in.betteranalytics.venueops.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;

/** A venue business subscribed to the platform. Not tenant-scoped itself. */
@Entity
@Table(name = "tenants")
public class Tenant extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String slug;
    @Column(nullable = false)
    private String name;
    @Column(name = "legal_name")
    private String legalName;
    private String gstin;
    @Column(name = "state_code", nullable = false)
    private String stateCode = "36";
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TenantPlan plan = TenantPlan.TRIAL;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TenantStatus status = TenantStatus.ACTIVE;
    @Column(name = "trial_ends_at")
    private Instant trialEndsAt;
    @Column(name = "owner_email", nullable = false)
    private String ownerEmail;
    private String phone;
    private String address;
    @Column(name = "webhook_secret", nullable = false)
    private String webhookSecret;

    protected Tenant() {}

    public Tenant(String slug, String name, String ownerEmail, String webhookSecret) {
        this.slug = slug;
        this.name = name;
        this.ownerEmail = ownerEmail;
        this.webhookSecret = webhookSecret;
    }

    public boolean isUsable(Instant now) {
        if (status != TenantStatus.ACTIVE) return false;
        return plan != TenantPlan.TRIAL || trialEndsAt == null || now.isBefore(trialEndsAt);
    }

    public String getSlug() { return slug; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLegalName() { return legalName; }
    public void setLegalName(String legalName) { this.legalName = legalName; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public String getStateCode() { return stateCode; }
    public void setStateCode(String stateCode) { this.stateCode = stateCode; }
    public TenantPlan getPlan() { return plan; }
    public void setPlan(TenantPlan plan) { this.plan = plan; }
    public TenantStatus getStatus() { return status; }
    public void setStatus(TenantStatus status) { this.status = status; }
    public Instant getTrialEndsAt() { return trialEndsAt; }
    public void setTrialEndsAt(Instant trialEndsAt) { this.trialEndsAt = trialEndsAt; }
    public String getOwnerEmail() { return ownerEmail; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getWebhookSecret() { return webhookSecret; }
}
