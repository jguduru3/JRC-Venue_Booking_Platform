package in.truerenewables.venueops.payments;

import in.truerenewables.venueops.audit.AuditService;
import in.truerenewables.venueops.bookings.Booking;
import in.truerenewables.venueops.bookings.BookingRepository;
import in.truerenewables.venueops.bookings.BookingStatus;
import in.truerenewables.venueops.common.BusinessException;
import in.truerenewables.venueops.common.IndianFinancialYear;
import in.truerenewables.venueops.common.LineItem;
import in.truerenewables.venueops.common.Money;
import in.truerenewables.venueops.common.NotFoundException;
import in.truerenewables.venueops.tenancy.CounterService;
import in.truerenewables.venueops.tenancy.CurrentTenant;
import in.truerenewables.venueops.tenancy.Tenant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class InvoiceService {
    private final InvoiceRepository invoices;
    private final BookingRepository bookings;
    private final CounterService counters;
    private final CurrentTenant currentTenant;
    private final AuditService audit;
    private final Clock clock;

    public InvoiceService(InvoiceRepository invoices, BookingRepository bookings, CounterService counters,
                          CurrentTenant currentTenant, AuditService audit, Clock clock) {
        this.invoices = invoices;
        this.bookings = bookings;
        this.counters = counters;
        this.currentTenant = currentTenant;
        this.audit = audit;
        this.clock = clock;
    }

    /** "JRC/2026-27/0001" — prefix from the tenant slug, sequence per financial year. */
    public String nextNumber(String kind) {
        Tenant t = currentTenant.get();
        String fy = IndianFinancialYear.of(LocalDate.now(clock));
        String prefix = t.getSlug().replaceAll("[^A-Za-z0-9]", "").toUpperCase();
        prefix = prefix.substring(0, Math.min(6, prefix.length()));
        long n = counters.next(kind + ":" + fy);
        return String.format("%s/%s%s/%04d", prefix, kind.equals("invoice") ? "" : kind.toUpperCase() + "/", fy, n);
    }

    @Transactional
    public Invoice issueForBooking(UUID bookingId) {
        Booking b = bookings.findById(bookingId).orElseThrow(() -> new NotFoundException("Booking", bookingId));
        if (b.getStatus() == BookingStatus.CANCELLED) throw new BusinessException("BOOKING_CANCELLED", "Booking is cancelled");
        return invoices.findFirstByBookingId(bookingId).orElseGet(() -> {
            Tenant t = currentTenant.get();
            List<LineItem> lines = new ArrayList<>();
            lines.add(new LineItem("HALL", "Hall rent", BigDecimal.valueOf(b.getDays()),
                    Money.round(b.getHallRent().divide(BigDecimal.valueOf(b.getDays()), 2, java.math.RoundingMode.HALF_UP))));
            lines.addAll(b.getLineItems());
            if (b.getDiscount().signum() > 0) {
                lines.add(new LineItem("DISC", "In-house package discount", BigDecimal.ONE, b.getDiscount().negate()));
            }
            String buyerState = GstCalculator.stateOf(b.getGstin(), t.getStateCode());
            GstCalculator.Split split = GstCalculator.split(b.getTaxableAmount(), t.getStateCode(), buyerState);
            String buyer = b.isCorporate() && b.getCompanyName() != null ? b.getCompanyName() : b.getCustomerName();
            Invoice inv = invoices.save(new Invoice(nextNumber("invoice"), bookingId, null, buyer, b.getGstin(), buyerState,
                    lines, split, LocalDate.now(clock)));
            audit.record("INVOICE_ISSUED", "Invoice", inv.getId(), inv.getNumber() + " for " + b.getReference());
            return inv;
        });
    }

    @Transactional
    public Invoice issueForStall(UUID stallId, String buyerName, String buyerGstin, String description, BigDecimal taxable) {
        return invoices.findFirstByStallId(stallId).orElseGet(() -> {
            Tenant t = currentTenant.get();
            String buyerState = GstCalculator.stateOf(buyerGstin, t.getStateCode());
            GstCalculator.Split split = GstCalculator.split(taxable, t.getStateCode(), buyerState);
            Invoice inv = invoices.save(new Invoice(nextNumber("invoice"), null, stallId, buyerName, buyerGstin, buyerState,
                    List.of(new LineItem("STALL", description, BigDecimal.ONE, taxable)), split, LocalDate.now(clock)));
            audit.record("INVOICE_ISSUED", "Invoice", inv.getId(), inv.getNumber() + " for stall " + description);
            return inv;
        });
    }

    @Transactional(readOnly = true)
    public Invoice get(UUID id) {
        return invoices.findById(id).orElseThrow(() -> new NotFoundException("Invoice", id));
    }

    @Transactional(readOnly = true)
    public List<Invoice> list() {
        return invoices.findAllByOrderByIssuedOnDesc();
    }
}
