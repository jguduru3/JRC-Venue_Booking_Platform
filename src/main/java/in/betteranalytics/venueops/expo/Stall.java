package in.betteranalytics.venueops.expo;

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
@Table(name = "stalls")
public class Stall extends TenantScopedEntity {
    public enum Status { FREE, HOLD, BOOKED }

    @Column(name = "expo_id", nullable = false)
    private UUID expoId;
    @Column(nullable = false)
    private String code;
    @Column(name = "size_sqft", nullable = false)
    private int sizeSqft;
    @Column(nullable = false)
    private BigDecimal price;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.FREE;
    @Column(name = "exhibitor_name")
    private String exhibitorName;
    @Column(name = "exhibitor_phone")
    private String exhibitorPhone;
    @Column(name = "exhibitor_gstin")
    private String exhibitorGstin;
    @Column(name = "power_kw")
    private BigDecimal powerKw;
    private String furniture;
    @Column(name = "held_until")
    private LocalDate heldUntil;
    @Column(name = "invoice_id")
    private UUID invoiceId;

    protected Stall() {}

    public Stall(UUID expoId, String code, int sizeSqft, BigDecimal price) {
        this.expoId = expoId;
        this.code = code;
        this.sizeSqft = sizeSqft;
        this.price = price;
    }

    public void hold(String name, String phone, String gstin, LocalDate until) {
        this.status = Status.HOLD;
        this.exhibitorName = name;
        this.exhibitorPhone = phone;
        this.exhibitorGstin = gstin;
        this.heldUntil = until;
    }

    public void release() {
        this.status = Status.FREE;
        this.exhibitorName = null;
        this.exhibitorPhone = null;
        this.exhibitorGstin = null;
        this.heldUntil = null;
        this.powerKw = null;
        this.furniture = null;
    }

    public UUID getExpoId() { return expoId; }
    public String getCode() { return code; }
    public int getSizeSqft() { return sizeSqft; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getExhibitorName() { return exhibitorName; }
    public String getExhibitorPhone() { return exhibitorPhone; }
    public String getExhibitorGstin() { return exhibitorGstin; }
    public BigDecimal getPowerKw() { return powerKw; }
    public void setPowerKw(BigDecimal powerKw) { this.powerKw = powerKw; }
    public String getFurniture() { return furniture; }
    public void setFurniture(String furniture) { this.furniture = furniture; }
    public LocalDate getHeldUntil() { return heldUntil; }
    public UUID getInvoiceId() { return invoiceId; }
    public void setInvoiceId(UUID invoiceId) { this.invoiceId = invoiceId; }
}
