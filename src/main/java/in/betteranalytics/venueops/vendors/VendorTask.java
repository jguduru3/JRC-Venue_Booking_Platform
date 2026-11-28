package in.betteranalytics.venueops.vendors;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "vendor_tasks")
public class VendorTask extends TenantScopedEntity {
    public enum Status { TODO, IN_PROGRESS, DONE }

    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;
    @Column(name = "vendor_id")
    private UUID vendorId;
    @Column(nullable = false)
    private String task;
    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.TODO;

    protected VendorTask() {}

    public VendorTask(UUID bookingId, UUID vendorId, String task, LocalDate dueDate) {
        this.bookingId = bookingId;
        this.vendorId = vendorId;
        this.task = task;
        this.dueDate = dueDate;
    }

    public UUID getBookingId() { return bookingId; }
    public UUID getVendorId() { return vendorId; }
    public void setVendorId(UUID vendorId) { this.vendorId = vendorId; }
    public String getTask() { return task; }
    public LocalDate getDueDate() { return dueDate; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
}
