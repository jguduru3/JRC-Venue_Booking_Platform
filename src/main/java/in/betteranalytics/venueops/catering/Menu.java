package in.betteranalytics.venueops.catering;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "menus")
public class Menu extends TenantScopedEntity {
    public enum Status { DRAFT, TASTING, APPROVED, SENT_TO_KITCHEN }

    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;
    @Column(nullable = false)
    private int headcount;
    @Column(name = "jain_count", nullable = false)
    private int jainCount;
    @Column(name = "no_onion_garlic_count", nullable = false)
    private int noOnionGarlicCount;
    @Column(name = "diabetic_count", nullable = false)
    private int diabeticCount;
    @Column(name = "price_per_plate", nullable = false)
    private BigDecimal pricePerPlate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.DRAFT;
    @Column(name = "tasting_on")
    private LocalDate tastingOn;
    @Column(name = "headcount_deadline")
    private LocalDate headcountDeadline;

    protected Menu() {}

    public Menu(UUID bookingId, int headcount, BigDecimal pricePerPlate, LocalDate tastingOn, LocalDate headcountDeadline) {
        this.bookingId = bookingId;
        this.headcount = headcount;
        this.pricePerPlate = pricePerPlate;
        this.tastingOn = tastingOn;
        this.headcountDeadline = headcountDeadline;
    }

    public UUID getBookingId() { return bookingId; }
    public int getHeadcount() { return headcount; }
    public void setHeadcount(int headcount) { this.headcount = headcount; }
    public int getJainCount() { return jainCount; }
    public void setJainCount(int jainCount) { this.jainCount = jainCount; }
    public int getNoOnionGarlicCount() { return noOnionGarlicCount; }
    public void setNoOnionGarlicCount(int noOnionGarlicCount) { this.noOnionGarlicCount = noOnionGarlicCount; }
    public int getDiabeticCount() { return diabeticCount; }
    public void setDiabeticCount(int diabeticCount) { this.diabeticCount = diabeticCount; }
    public BigDecimal getPricePerPlate() { return pricePerPlate; }
    public void setPricePerPlate(BigDecimal pricePerPlate) { this.pricePerPlate = pricePerPlate; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public LocalDate getTastingOn() { return tastingOn; }
    public void setTastingOn(LocalDate tastingOn) { this.tastingOn = tastingOn; }
    public LocalDate getHeadcountDeadline() { return headcountDeadline; }
}
