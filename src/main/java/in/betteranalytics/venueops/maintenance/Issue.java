package in.betteranalytics.venueops.maintenance;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "issues")
public class Issue extends TenantScopedEntity {
    public enum Priority { LOW, MED, HIGH }
    public enum Status { OPEN, ASSIGNED, IN_PROGRESS, RESOLVED }
    public enum Source { STAFF, GUEST }

    @Column(nullable = false)
    private String area;
    @Column(nullable = false)
    private String description;
    private String location;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Priority priority;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.OPEN;
    private String assignee;
    @Column(name = "photo_key")
    private String photoKey;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Source source;
    @Column(name = "reported_by", nullable = false)
    private String reportedBy;
    @Column(name = "booking_id")
    private UUID bookingId;
    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected Issue() {}

    public Issue(String area, String description, String location, Priority priority, Source source, String reportedBy, UUID bookingId) {
        this.area = area;
        this.description = description;
        this.location = location;
        this.priority = priority;
        this.source = source;
        this.reportedBy = reportedBy;
        this.bookingId = bookingId;
    }

    public String getArea() { return area; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getAssignee() { return assignee; }
    public void setAssignee(String assignee) { this.assignee = assignee; }
    public String getPhotoKey() { return photoKey; }
    public void setPhotoKey(String photoKey) { this.photoKey = photoKey; }
    public Source getSource() { return source; }
    public String getReportedBy() { return reportedBy; }
    public UUID getBookingId() { return bookingId; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
}
