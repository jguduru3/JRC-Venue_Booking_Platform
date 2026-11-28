package in.betteranalytics.venueops.delegates;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delegates")
public class Delegate extends TenantScopedEntity {
    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;
    @Column(nullable = false)
    private String name;
    private String email;
    private String phone;
    private String company;
    /** DELEGATE, SPEAKER, PARTNER, MEDIA, VIP ... */
    @Column(name = "delegate_type", nullable = false)
    private String delegateType;
    @Column(name = "pass_code", nullable = false)
    private String passCode;
    @Column(name = "checked_in_at")
    private Instant checkedInAt;

    protected Delegate() {}

    public Delegate(UUID bookingId, String name, String email, String phone, String company, String delegateType, String passCode) {
        this.bookingId = bookingId;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.company = company;
        this.delegateType = delegateType;
        this.passCode = passCode;
    }

    public UUID getBookingId() { return bookingId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getCompany() { return company; }
    public String getDelegateType() { return delegateType; }
    public String getPassCode() { return passCode; }
    public Instant getCheckedInAt() { return checkedInAt; }
    public void setCheckedInAt(Instant checkedInAt) { this.checkedInAt = checkedInAt; }
}
