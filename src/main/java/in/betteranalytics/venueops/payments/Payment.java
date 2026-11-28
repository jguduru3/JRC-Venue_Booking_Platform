package in.betteranalytics.venueops.payments;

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
@Table(name = "payments")
public class Payment extends TenantScopedEntity {
    @Column(name = "booking_id")
    private UUID bookingId;
    @Column(name = "stall_id")
    private UUID stallId;
    @Column(nullable = false)
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMode mode;
    private String reference;
    @Column(name = "paid_on", nullable = false)
    private LocalDate paidOn;
    @Column(name = "received_by", nullable = false)
    private String receivedBy;
    @Column(name = "receipt_no", nullable = false)
    private String receiptNo;

    protected Payment() {}

    public Payment(UUID bookingId, UUID stallId, BigDecimal amount, PaymentMode mode, String reference,
                   LocalDate paidOn, String receivedBy, String receiptNo) {
        this.bookingId = bookingId;
        this.stallId = stallId;
        this.amount = amount;
        this.mode = mode;
        this.reference = reference;
        this.paidOn = paidOn;
        this.receivedBy = receivedBy;
        this.receiptNo = receiptNo;
    }

    public UUID getBookingId() { return bookingId; }
    public UUID getStallId() { return stallId; }
    public BigDecimal getAmount() { return amount; }
    public PaymentMode getMode() { return mode; }
    public String getReference() { return reference; }
    public LocalDate getPaidOn() { return paidOn; }
    public String getReceivedBy() { return receivedBy; }
    public String getReceiptNo() { return receiptNo; }
}
