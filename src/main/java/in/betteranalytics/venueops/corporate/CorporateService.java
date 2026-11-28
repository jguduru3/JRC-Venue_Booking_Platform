package in.betteranalytics.venueops.corporate;

import in.betteranalytics.venueops.audit.AuditService;
import in.betteranalytics.venueops.bookings.BookingRepository;
import in.betteranalytics.venueops.common.BusinessException;
import in.betteranalytics.venueops.common.LineItem;
import in.betteranalytics.venueops.common.Money;
import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.enquiries.EnquiryService;
import in.betteranalytics.venueops.payments.InvoiceService;
import in.betteranalytics.venueops.tenancy.CurrentTenant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class CorporateService {
    public static final int QUOTE_VALID_DAYS = 15;

    private final QuotationRepository quotes;
    private final SecurityDepositRepository deposits;
    private final UtilityReadingRepository utilities;
    private final EnquiryService enquiries;
    private final BookingRepository bookings;
    private final InvoiceService invoices;
    private final CurrentTenant currentTenant;
    private final AuditService audit;
    private final Clock clock;

    public CorporateService(QuotationRepository quotes, SecurityDepositRepository deposits, UtilityReadingRepository utilities,
                            EnquiryService enquiries, BookingRepository bookings, InvoiceService invoices,
                            CurrentTenant currentTenant, AuditService audit, Clock clock) {
        this.quotes = quotes;
        this.deposits = deposits;
        this.utilities = utilities;
        this.enquiries = enquiries;
        this.bookings = bookings;
        this.invoices = invoices;
        this.currentTenant = currentTenant;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public Quotation createQuote(UUID enquiryId, List<LineItem> lines) {
        currentTenant.requireConventionModules();
        enquiries.get(enquiryId);
        if (lines == null || lines.isEmpty()) throw new IllegalArgumentException("At least one line item is required");
        BigDecimal taxable = Money.round(lines.stream().map(LineItem::amount).reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal gst = Money.gst(taxable);
        Quotation q = quotes.save(new Quotation(invoices.nextNumber("q"), enquiryId, lines, taxable, gst,
                Money.round(taxable.add(gst)), LocalDate.now(clock).plusDays(QUOTE_VALID_DAYS)));
        audit.record("QUOTATION_SENT", "Quotation", q.getId(), q.getNumber() + " " + q.getTotal());
        return q;
    }

    @Transactional
    public Quotation setQuoteStatus(UUID id, QuotationStatus status) {
        Quotation q = quotes.findById(id).orElseThrow(() -> new NotFoundException("Quotation", id));
        if (q.getStatus() != QuotationStatus.SENT) throw new BusinessException("QUOTE_CLOSED", "Quotation is " + q.getStatus());
        if (status == QuotationStatus.ACCEPTED && q.getValidUntil().isBefore(LocalDate.now(clock))) {
            throw new BusinessException("QUOTE_EXPIRED", "Quotation expired on " + q.getValidUntil());
        }
        q.setStatus(status);
        audit.record("QUOTATION_" + status, "Quotation", id, q.getNumber());
        return q;
    }

    @Transactional
    public int expireOldQuotes() {
        List<Quotation> old = quotes.findByStatusAndValidUntilBefore(QuotationStatus.SENT, LocalDate.now(clock));
        old.forEach(q -> q.setStatus(QuotationStatus.EXPIRED));
        return old.size();
    }

    @Transactional(readOnly = true)
    public List<Quotation> quotes(UUID enquiryId) {
        return enquiryId == null ? quotes.findAllByOrderByCreatedAtDesc() : quotes.findByEnquiryIdOrderByCreatedAtDesc(enquiryId);
    }

    @Transactional
    public SecurityDeposit holdDeposit(UUID bookingId, BigDecimal amount) {
        bookings.findById(bookingId).orElseThrow(() -> new NotFoundException("Booking", bookingId));
        if (amount.signum() <= 0) throw new IllegalArgumentException("amount must be positive");
        SecurityDeposit d = deposits.save(new SecurityDeposit(bookingId, Money.round(amount)));
        audit.record("DEPOSIT_HELD", "Booking", bookingId, amount.toPlainString());
        return d;
    }

    @Transactional
    public SecurityDeposit settleDeposit(UUID depositId, BigDecimal deductions, String notes) {
        SecurityDeposit d = deposits.findById(depositId).orElseThrow(() -> new NotFoundException("Deposit", depositId));
        if (!SecurityDeposit.HELD.equals(d.getStatus())) throw new BusinessException("DEPOSIT_SETTLED", "Deposit already settled");
        if (deductions.signum() < 0 || deductions.compareTo(d.getAmount()) > 0) {
            throw new IllegalArgumentException("Deductions must be between 0 and the deposit amount");
        }
        d.settle(Money.round(deductions), notes, LocalDate.now(clock));
        audit.record("DEPOSIT_SETTLED", "Booking", d.getBookingId(), "deducted " + deductions + " refunded " + d.getRefundedAmount());
        return d;
    }

    @Transactional(readOnly = true)
    public List<SecurityDeposit> heldDeposits() {
        return deposits.findByStatus(SecurityDeposit.HELD);
    }

    @Transactional
    public UtilityReading recordUtility(UUID bookingId, BigDecimal opening, BigDecimal closing, BigDecimal rate) {
        bookings.findById(bookingId).orElseThrow(() -> new NotFoundException("Booking", bookingId));
        if (closing.compareTo(opening) < 0) throw new IllegalArgumentException("Closing reading is below opening reading");
        BigDecimal amount = Money.round(closing.subtract(opening).multiply(rate));
        UtilityReading u = utilities.save(new UtilityReading(bookingId, opening, closing, rate, amount, LocalDate.now(clock)));
        audit.record("UTILITY_BILLED", "Booking", bookingId, amount.toPlainString());
        return u;
    }

    @Transactional(readOnly = true)
    public List<UtilityReading> utilities(UUID bookingId) {
        return utilities.findByBookingId(bookingId);
    }
}
