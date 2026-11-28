package in.betteranalytics.venueops.corporate;

import in.betteranalytics.venueops.common.LineItem;
import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "quotations")
public class Quotation extends TenantScopedEntity {
    @Column(nullable = false)
    private String number;
    @Column(name = "enquiry_id", nullable = false)
    private UUID enquiryId;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "line_items", nullable = false, columnDefinition = "jsonb")
    private List<LineItem> lineItems = new ArrayList<>();
    @Column(nullable = false)
    private BigDecimal taxable;
    @Column(nullable = false)
    private BigDecimal gst;
    @Column(nullable = false)
    private BigDecimal total;
    @Column(name = "valid_until", nullable = false)
    private LocalDate validUntil;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private QuotationStatus status = QuotationStatus.SENT;

    protected Quotation() {}

    public Quotation(String number, UUID enquiryId, List<LineItem> lineItems, BigDecimal taxable, BigDecimal gst,
                     BigDecimal total, LocalDate validUntil) {
        this.number = number;
        this.enquiryId = enquiryId;
        this.lineItems = new ArrayList<>(lineItems);
        this.taxable = taxable;
        this.gst = gst;
        this.total = total;
        this.validUntil = validUntil;
    }

    public String getNumber() { return number; }
    public UUID getEnquiryId() { return enquiryId; }
    public List<LineItem> getLineItems() { return lineItems; }
    public BigDecimal getTaxable() { return taxable; }
    public BigDecimal getGst() { return gst; }
    public BigDecimal getTotal() { return total; }
    public LocalDate getValidUntil() { return validUntil; }
    public QuotationStatus getStatus() { return status; }
    public void setStatus(QuotationStatus status) { this.status = status; }
}
