package in.betteranalytics.venueops.bookings;

import in.betteranalytics.venueops.common.LineItem;
import in.betteranalytics.venueops.common.TenantScopedEntity;
import in.betteranalytics.venueops.halls.Slot;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "bookings")
public class Booking extends TenantScopedEntity {
    @Column(nullable = false)
    private String reference;
    @Column(name = "enquiry_id")
    private UUID enquiryId;
    @Column(name = "customer_name", nullable = false)
    private String customerName;
    @Column(name = "customer_phone", nullable = false)
    private String customerPhone;
    @Column(name = "customer_email")
    private String customerEmail;
    @Column(name = "event_type", nullable = false)
    private String eventType;
    @Column(name = "hall_id", nullable = false)
    private UUID hallId;
    @Column(name = "section_code")
    private String sectionCode;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Slot slot;
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;
    @Column(nullable = false)
    private int days = 1;
    @Column(name = "setup_days", nullable = false)
    private int setupDays;
    @Column(name = "teardown_days", nullable = false)
    private int teardownDays;
    @Column(nullable = false)
    private int guests;
    @Enumerated(EnumType.STRING)
    @Column(name = "package_type", nullable = false)
    private PackageType packageType;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "line_items", nullable = false, columnDefinition = "jsonb")
    private List<LineItem> lineItems = new ArrayList<>();
    @Column(name = "hall_rent", nullable = false)
    private BigDecimal hallRent;
    /** The venue's rules at confirmation; these terms govern refunds even if the venue changes its policy later. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private in.betteranalytics.venueops.settings.VenuePolicy policy;
    @Column(name = "services_amount", nullable = false)
    private BigDecimal servicesAmount;
    @Column(nullable = false)
    private BigDecimal discount;
    @Column(name = "taxable_amount", nullable = false)
    private BigDecimal taxableAmount;
    @Column(name = "gst_amount", nullable = false)
    private BigDecimal gstAmount;
    @Column(nullable = false)
    private BigDecimal total;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status = BookingStatus.CONFIRMED;
    @Column(nullable = false)
    private boolean corporate;
    @Column(name = "company_name")
    private String companyName;
    private String gstin;
    @Column(name = "cancelled_at")
    private Instant cancelledAt;
    @Column(name = "cancellation_reason")
    private String cancellationReason;
    @Column(name = "refund_amount")
    private BigDecimal refundAmount;

    protected Booking() {}

    public Booking(String reference, String customerName, String customerPhone, String eventType, UUID hallId,
                   String sectionCode, Slot slot, LocalDate startDate, int days, int guests, PackageType packageType) {
        this.reference = reference;
        this.customerName = customerName;
        this.customerPhone = customerPhone;
        this.eventType = eventType;
        this.hallId = hallId;
        this.sectionCode = sectionCode;
        this.slot = slot;
        this.startDate = startDate;
        this.days = days;
        this.guests = guests;
        this.packageType = packageType;
    }

    /** Last event day (excluding teardown). */
    public LocalDate endDate() {
        return startDate.plusDays(days - 1L);
    }

    /** First and last day the hall is occupied, including setup and teardown. */
    public LocalDate occupiedFrom() { return startDate.minusDays(setupDays); }
    public LocalDate occupiedTo() { return endDate().plusDays(teardownDays); }

    public void applyPricing(PricingService.Pricing p) {
        this.hallRent = p.hallRent();
        this.servicesAmount = p.services();
        this.discount = p.discount();
        this.taxableAmount = p.taxable();
        this.gstAmount = p.gst();
        this.total = p.total();
    }

    public void cancel(Instant at, String reason, BigDecimal refund) {
        this.status = BookingStatus.CANCELLED;
        this.cancelledAt = at;
        this.cancellationReason = reason;
        this.refundAmount = refund;
    }

    public String getReference() { return reference; }
    public UUID getEnquiryId() { return enquiryId; }
    public void setEnquiryId(UUID enquiryId) { this.enquiryId = enquiryId; }
    public String getCustomerName() { return customerName; }
    public String getCustomerPhone() { return customerPhone; }
    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
    public String getEventType() { return eventType; }
    public UUID getHallId() { return hallId; }
    public String getSectionCode() { return sectionCode; }
    public Slot getSlot() { return slot; }
    public LocalDate getStartDate() { return startDate; }
    public int getDays() { return days; }
    public int getSetupDays() { return setupDays; }
    public void setSetupDays(int setupDays) { this.setupDays = setupDays; }
    public int getTeardownDays() { return teardownDays; }
    public void setTeardownDays(int teardownDays) { this.teardownDays = teardownDays; }
    public int getGuests() { return guests; }
    public PackageType getPackageType() { return packageType; }
    public List<LineItem> getLineItems() { return lineItems; }
    public void setLineItems(List<LineItem> lineItems) { this.lineItems = new ArrayList<>(lineItems); }
    public BigDecimal getHallRent() { return hallRent; }
    public BigDecimal getServicesAmount() { return servicesAmount; }
    public BigDecimal getDiscount() { return discount; }
    public BigDecimal getTaxableAmount() { return taxableAmount; }
    public BigDecimal getGstAmount() { return gstAmount; }
    public BigDecimal getTotal() { return total; }
    public BookingStatus getStatus() { return status; }
    public void setStatus(BookingStatus status) { this.status = status; }
    public boolean isCorporate() { return corporate; }
    public void setCorporate(boolean corporate) { this.corporate = corporate; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public in.betteranalytics.venueops.settings.VenuePolicy getPolicy() { return policy; }
    public void setPolicy(in.betteranalytics.venueops.settings.VenuePolicy policy) { this.policy = policy; }
    public Instant getCancelledAt() { return cancelledAt; }
    public String getCancellationReason() { return cancellationReason; }
    public BigDecimal getRefundAmount() { return refundAmount; }
}
