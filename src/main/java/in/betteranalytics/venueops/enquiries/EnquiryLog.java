package in.betteranalytics.venueops.enquiries;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "enquiry_logs")
public class EnquiryLog extends TenantScopedEntity {
    @Column(name = "enquiry_id", nullable = false)
    private UUID enquiryId;
    @Column(nullable = false)
    private String note;
    @Column(name = "by_user", nullable = false)
    private String byUser;

    protected EnquiryLog() {}

    public EnquiryLog(UUID enquiryId, String note, String byUser) {
        this.enquiryId = enquiryId;
        this.note = note;
        this.byUser = byUser;
    }

    public UUID getEnquiryId() { return enquiryId; }
    public String getNote() { return note; }
    public String getByUser() { return byUser; }
}
