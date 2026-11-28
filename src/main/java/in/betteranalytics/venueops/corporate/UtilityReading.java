package in.betteranalytics.venueops.corporate;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Electricity billed on actual meter readings (common for expos and multi-day conferences). */
@Entity
@Table(name = "utility_readings")
public class UtilityReading extends TenantScopedEntity {
    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;
    @Column(name = "opening_kwh", nullable = false)
    private BigDecimal openingKwh;
    @Column(name = "closing_kwh", nullable = false)
    private BigDecimal closingKwh;
    @Column(name = "rate_per_kwh", nullable = false)
    private BigDecimal ratePerKwh;
    @Column(nullable = false)
    private BigDecimal amount;
    @Column(name = "recorded_on", nullable = false)
    private LocalDate recordedOn;

    protected UtilityReading() {}

    public UtilityReading(UUID bookingId, BigDecimal openingKwh, BigDecimal closingKwh, BigDecimal ratePerKwh,
                          BigDecimal amount, LocalDate recordedOn) {
        this.bookingId = bookingId;
        this.openingKwh = openingKwh;
        this.closingKwh = closingKwh;
        this.ratePerKwh = ratePerKwh;
        this.amount = amount;
        this.recordedOn = recordedOn;
    }

    public UUID getBookingId() { return bookingId; }
    public BigDecimal getOpeningKwh() { return openingKwh; }
    public BigDecimal getClosingKwh() { return closingKwh; }
    public BigDecimal getRatePerKwh() { return ratePerKwh; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getRecordedOn() { return recordedOn; }
}
