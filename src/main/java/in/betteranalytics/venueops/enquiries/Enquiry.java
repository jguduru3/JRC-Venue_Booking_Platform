package in.betteranalytics.venueops.enquiries;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "enquiries")
public class Enquiry extends TenantScopedEntity {
    @Column(name = "customer_name", nullable = false)
    private String customerName;
    @Column(nullable = false)
    private String phone;
    private String email;
    @Column(name = "event_type", nullable = false)
    private String eventType;
    @Column(name = "event_date")
    private LocalDate eventDate;
    private Integer guests;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EnquirySource source;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EnquiryStage stage = EnquiryStage.NEW;
    private String owner;
    @Column(name = "follow_up_on")
    private LocalDate followUpOn;
    @Column(name = "hall_id")
    private UUID hallId;
    @Column(nullable = false)
    private boolean corporate;
    @Column(name = "company_name")
    private String companyName;
    private String gstin;
    private String notes;
    @Column(name = "lost_reason")
    private String lostReason;
    @Column(name = "booking_id")
    private UUID bookingId;

    protected Enquiry() {}

    public Enquiry(String customerName, String phone, String eventType, EnquirySource source) {
        this.customerName = customerName;
        this.phone = phone;
        this.eventType = eventType;
        this.source = source;
    }

    public String getCustomerName() { return customerName; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getEventType() { return eventType; }
    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }
    public Integer getGuests() { return guests; }
    public void setGuests(Integer guests) { this.guests = guests; }
    public EnquirySource getSource() { return source; }
    public EnquiryStage getStage() { return stage; }
    public void setStage(EnquiryStage stage) { this.stage = stage; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public LocalDate getFollowUpOn() { return followUpOn; }
    public void setFollowUpOn(LocalDate followUpOn) { this.followUpOn = followUpOn; }
    public UUID getHallId() { return hallId; }
    public void setHallId(UUID hallId) { this.hallId = hallId; }
    public boolean isCorporate() { return corporate; }
    public void setCorporate(boolean corporate) { this.corporate = corporate; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getLostReason() { return lostReason; }
    public void setLostReason(String lostReason) { this.lostReason = lostReason; }
    public UUID getBookingId() { return bookingId; }
    public void setBookingId(UUID bookingId) { this.bookingId = bookingId; }
}
