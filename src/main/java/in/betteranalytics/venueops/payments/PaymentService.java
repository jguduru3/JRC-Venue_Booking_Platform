package in.betteranalytics.venueops.payments;

import in.betteranalytics.venueops.audit.AuditService;
import in.betteranalytics.venueops.bookings.Booking;
import in.betteranalytics.venueops.bookings.BookingRepository;
import in.betteranalytics.venueops.bookings.BookingStatus;
import in.betteranalytics.venueops.bookings.Dues;
import in.betteranalytics.venueops.bookings.InstalmentRepository;
import in.betteranalytics.venueops.common.BusinessException;
import in.betteranalytics.venueops.common.IndianFinancialYear;
import in.betteranalytics.venueops.common.Money;
import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.integration.Notification;
import in.betteranalytics.venueops.integration.NotificationGateway;
import in.betteranalytics.venueops.integration.PaymentGateway;
import in.betteranalytics.venueops.security.CurrentUser;
import in.betteranalytics.venueops.tenancy.CounterService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentService {
    private final PaymentRepository payments;
    private final BookingRepository bookings;
    private final InstalmentRepository instalments;
    private final CounterService counters;
    private final NotificationGateway notify;
    private final PaymentGateway gateway;
    private final AuditService audit;
    private final Clock clock;

    public PaymentService(PaymentRepository payments, BookingRepository bookings, InstalmentRepository instalments,
                          CounterService counters, NotificationGateway notify, PaymentGateway gateway,
                          AuditService audit, Clock clock) {
        this.payments = payments;
        this.bookings = bookings;
        this.instalments = instalments;
        this.counters = counters;
        this.notify = notify;
        this.gateway = gateway;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public Payment recordForBooking(UUID bookingId, BigDecimal amount, PaymentMode mode, String reference) {
        if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("amount must be positive");
        requireReference(mode, reference);
        Booking b = bookings.findById(bookingId).orElseThrow(() -> new NotFoundException("Booking", bookingId));
        if (b.getStatus() == BookingStatus.CANCELLED) throw new BusinessException("BOOKING_CANCELLED", "Booking is cancelled");
        if (reference != null && !reference.isBlank() && payments.findFirstByReference(reference).isPresent()) {
            throw new BusinessException("DUPLICATE_PAYMENT", "A payment with reference " + reference + " already exists");
        }
        BigDecimal balance = b.getTotal().subtract(payments.sumByBookingId(bookingId));
        if (amount.compareTo(balance) > 0) {
            throw new BusinessException("OVERPAYMENT", "Amount exceeds the balance of " + Money.round(balance));
        }
        Payment p = payments.save(new Payment(bookingId, null, Money.round(amount), mode, reference,
                LocalDate.now(clock), CurrentUser.name(), receiptNo()));
        audit.record("PAYMENT_RECORDED", "Booking", bookingId, p.getReceiptNo() + " " + p.getAmount() + " " + mode);
        notify.send(new Notification(Notification.Channel.WHATSAPP, b.getCustomerPhone(), "payment_receipt",
                Map.of("name", b.getCustomerName(), "amount", p.getAmount().toPlainString(), "receipt", p.getReceiptNo(),
                        "balance", Money.round(balance.subtract(amount)).toPlainString())));
        return p;
    }

    @Transactional
    public Payment recordForStall(UUID stallId, BigDecimal amount, PaymentMode mode, String reference) {
        if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("amount must be positive");
        requireReference(mode, reference);
        Payment p = payments.save(new Payment(null, stallId, Money.round(amount), mode, reference,
                LocalDate.now(clock), CurrentUser.name(), receiptNo()));
        audit.record("PAYMENT_RECORDED", "Stall", stallId, p.getReceiptNo() + " " + p.getAmount());
        return p;
    }

    private String receiptNo() {
        String fy = IndianFinancialYear.of(LocalDate.now(clock));
        return String.format("RCPT/%s/%05d", fy, counters.next("receipt:" + fy));
    }

    @Transactional(readOnly = true)
    public List<Payment> list(LocalDate from, LocalDate to) {
        return payments.findByPaidOnBetweenOrderByPaidOnDesc(from, to);
    }

    @Transactional(readOnly = true)
    public List<Payment> forBooking(UUID bookingId) {
        return payments.findByBookingIdOrderByPaidOnAsc(bookingId);
    }

    /** Anything but cash must carry the bank/UPI/cheque/gateway reference so accounts can reconcile it. */
    private static void requireReference(PaymentMode mode, String reference) {
        if (mode != PaymentMode.CASH && (reference == null || reference.isBlank())) {
            throw new IllegalArgumentException("A reference (UTR, cheque or transaction number) is required for " + mode + " payments");
        }
    }

    public record DueRow(UUID bookingId, String reference, String customerName, LocalDate eventDate, BigDecimal total,
                         BigDecimal paid, BigDecimal balance, Dues.Line nextDue, boolean overdue) {}

    public record Outstanding(BigDecimal totalOutstanding, int overdueCount, List<DueRow> rows) {}

    @Transactional(readOnly = true)
    public Outstanding outstanding() {
        LocalDate today = LocalDate.now(clock);
        List<DueRow> rows = new ArrayList<>();
        BigDecimal sum = BigDecimal.ZERO;
        int overdue = 0;
        for (Booking b : bookings.findByStatus(BookingStatus.CONFIRMED)) {
            Dues.Summary s = Dues.of(instalments.findByBookingIdOrderBySeqAsc(b.getId()), b.getTotal(),
                    payments.sumByBookingId(b.getId()), today);
            if (s.balance().signum() <= 0) continue;
            rows.add(new DueRow(b.getId(), b.getReference(), b.getCustomerName(), b.getStartDate(), b.getTotal(),
                    s.paid(), s.balance(), s.nextDue(), s.overdue()));
            sum = sum.add(s.balance());
            if (s.overdue()) overdue++;
        }
        rows.sort((a, c) -> Boolean.compare(c.overdue(), a.overdue()) != 0 ? Boolean.compare(c.overdue(), a.overdue())
                : a.eventDate().compareTo(c.eventDate()));
        return new Outstanding(Money.round(sum), overdue, rows);
    }

    /** Payment link for the next instalment (or the full balance), sent to the customer on WhatsApp. */
    @Transactional(readOnly = true)
    public PaymentGateway.PaymentLink paymentLink(UUID bookingId) {
        Booking b = bookings.findById(bookingId).orElseThrow(() -> new NotFoundException("Booking", bookingId));
        Dues.Summary s = Dues.of(instalments.findByBookingIdOrderBySeqAsc(bookingId), b.getTotal(),
                payments.sumByBookingId(bookingId), LocalDate.now(clock));
        if (s.balance().signum() <= 0) throw new BusinessException("FULLY_PAID", "Nothing is due on this booking");
        BigDecimal amount = s.nextDue() != null ? s.nextDue().outstanding() : s.balance();
        PaymentGateway.PaymentLink link = gateway.createLink(b.getReference(), amount, b.getCustomerPhone(),
                "Instalment for " + b.getReference());
        notify.send(new Notification(Notification.Channel.WHATSAPP, b.getCustomerPhone(), "payment_link",
                Map.of("amount", amount.toPlainString(), "url", link.url())));
        return link;
    }
}
