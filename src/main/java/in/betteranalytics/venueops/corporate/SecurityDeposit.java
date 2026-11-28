package in.betteranalytics.venueops.corporate;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "security_deposits")
public class SecurityDeposit extends TenantScopedEntity {
    public static final String HELD = "HELD";
    public static final String SETTLED = "SETTLED";

    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;
    @Column(nullable = false)
    private BigDecimal amount;
    @Column(nullable = false)
    private String status = HELD;
    @Column(nullable = false)
    private BigDecimal deductions = BigDecimal.ZERO;
    @Column(name = "refunded_amount")
    private BigDecimal refundedAmount;
    private String notes;
    @Column(name = "settled_on")
    private LocalDate settledOn;

    protected SecurityDeposit() {}

    public SecurityDeposit(UUID bookingId, BigDecimal amount) {
        this.bookingId = bookingId;
        this.amount = amount;
    }

    public void settle(BigDecimal deductions, String notes, LocalDate on) {
        this.deductions = deductions;
        this.refundedAmount = amount.subtract(deductions);
        this.notes = notes;
        this.settledOn = on;
        this.status = SETTLED;
    }

    public UUID getBookingId() { return bookingId; }
    public BigDecimal getAmount() { return amount; }
    public String getStatus() { return status; }
    public BigDecimal getDeductions() { return deductions; }
    public BigDecimal getRefundedAmount() { return refundedAmount; }
    public String getNotes() { return notes; }
    public LocalDate getSettledOn() { return settledOn; }
}
