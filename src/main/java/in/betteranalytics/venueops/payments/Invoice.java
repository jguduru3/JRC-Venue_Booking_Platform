package in.betteranalytics.venueops.payments;

import in.betteranalytics.venueops.common.LineItem;
import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** GST tax invoice. Numbers are sequential per tenant per financial year and never reused. */
@Entity
@Table(name = "invoices")
public class Invoice extends TenantScopedEntity {
    @Column(nullable = false)
    private String number;
    @Column(name = "booking_id")
    private UUID bookingId;
    @Column(name = "stall_id")
    private UUID stallId;
    @Column(name = "buyer_name", nullable = false)
    private String buyerName;
    @Column(name = "buyer_gstin")
    private String buyerGstin;
    @Column(name = "buyer_state_code", nullable = false)
    private String buyerStateCode;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "line_items", nullable = false, columnDefinition = "jsonb")
    private List<LineItem> lineItems = new ArrayList<>();
    @Column(nullable = false)
    private BigDecimal taxable;
    @Column(nullable = false)
    private BigDecimal cgst;
    @Column(nullable = false)
    private BigDecimal sgst;
    @Column(nullable = false)
    private BigDecimal igst;
    @Column(nullable = false)
    private BigDecimal total;
    @Column(name = "issued_on", nullable = false)
    private LocalDate issuedOn;

    protected Invoice() {}

    public Invoice(String number, UUID bookingId, UUID stallId, String buyerName, String buyerGstin, String buyerStateCode,
                   List<LineItem> lineItems, GstCalculator.Split split, LocalDate issuedOn) {
        this.number = number;
        this.bookingId = bookingId;
        this.stallId = stallId;
        this.buyerName = buyerName;
        this.buyerGstin = buyerGstin;
        this.buyerStateCode = buyerStateCode;
        this.lineItems = new ArrayList<>(lineItems);
        this.taxable = split.taxable();
        this.cgst = split.cgst();
        this.sgst = split.sgst();
        this.igst = split.igst();
        this.total = split.total();
        this.issuedOn = issuedOn;
    }

    public String getNumber() { return number; }
    public UUID getBookingId() { return bookingId; }
    public UUID getStallId() { return stallId; }
    public String getBuyerName() { return buyerName; }
    public String getBuyerGstin() { return buyerGstin; }
    public String getBuyerStateCode() { return buyerStateCode; }
    public List<LineItem> getLineItems() { return lineItems; }
    public BigDecimal getTaxable() { return taxable; }
    public BigDecimal getCgst() { return cgst; }
    public BigDecimal getSgst() { return sgst; }
    public BigDecimal getIgst() { return igst; }
    public BigDecimal getTotal() { return total; }
    public LocalDate getIssuedOn() { return issuedOn; }
}
