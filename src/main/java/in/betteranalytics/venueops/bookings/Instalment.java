package in.betteranalytics.venueops.bookings;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "instalments")
public class Instalment extends TenantScopedEntity {
    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;
    @Column(nullable = false)
    private int seq;
    @Column(nullable = false)
    private String label;
    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;
    @Column(nullable = false)
    private BigDecimal amount;

    protected Instalment() {}

    public Instalment(UUID bookingId, int seq, String label, LocalDate dueDate, BigDecimal amount) {
        this.bookingId = bookingId;
        this.seq = seq;
        this.label = label;
        this.dueDate = dueDate;
        this.amount = amount;
    }

    public UUID getBookingId() { return bookingId; }
    public int getSeq() { return seq; }
    public String getLabel() { return label; }
    public LocalDate getDueDate() { return dueDate; }
    public BigDecimal getAmount() { return amount; }
}
