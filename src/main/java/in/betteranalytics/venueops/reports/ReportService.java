package in.betteranalytics.venueops.reports;

import in.betteranalytics.venueops.bookings.AvailabilityService;
import in.betteranalytics.venueops.bookings.Booking;
import in.betteranalytics.venueops.bookings.BookingRepository;
import in.betteranalytics.venueops.bookings.BookingService;
import in.betteranalytics.venueops.bookings.BookingStatus;
import in.betteranalytics.venueops.bookings.Dues;
import in.betteranalytics.venueops.common.Money;
import in.betteranalytics.venueops.enquiries.Enquiry;
import in.betteranalytics.venueops.enquiries.EnquiryService;
import in.betteranalytics.venueops.enquiries.EnquiryStage;
import in.betteranalytics.venueops.halls.Hall;
import in.betteranalytics.venueops.halls.HallRepository;
import in.betteranalytics.venueops.maintenance.Issue;
import in.betteranalytics.venueops.maintenance.IssueService;
import in.betteranalytics.venueops.payments.Payment;
import in.betteranalytics.venueops.payments.PaymentRepository;
import in.betteranalytics.venueops.payments.PaymentService;
import in.betteranalytics.venueops.vendors.VendorService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The owner's "Today" command centre and revenue reports. */
@Service
public class ReportService {
    private final BookingService bookingService;
    private final BookingRepository bookings;
    private final PaymentRepository payments;
    private final PaymentService paymentService;
    private final EnquiryService enquiries;
    private final IssueService issues;
    private final VendorService vendors;
    private final AvailabilityService availability;
    private final HallRepository halls;
    private final Clock clock;

    public ReportService(BookingService bookingService, BookingRepository bookings, PaymentRepository payments,
                         PaymentService paymentService, EnquiryService enquiries, IssueService issues,
                         VendorService vendors, AvailabilityService availability, HallRepository halls, Clock clock) {
        this.bookingService = bookingService;
        this.bookings = bookings;
        this.payments = payments;
        this.paymentService = paymentService;
        this.enquiries = enquiries;
        this.issues = issues;
        this.vendors = vendors;
        this.availability = availability;
        this.halls = halls;
        this.clock = clock;
    }

    public record NextEvent(UUID bookingId, String reference, String customerName, String eventType, LocalDate date,
                            int days, String hallName, int guests, BigDecimal total, int paidPct, int readinessPct,
                            Dues.Line nextDue) {}
    public record Kpis(BigDecimal confirmedNext90, int confirmedNext90Count, BigDecimal collectedThisMonth,
                       int paymentsThisMonth, BigDecimal outstanding, int overdueInstalments, int occupancy30Pct,
                       int busyHallDays30, long newEnquiries7d, int overdueFollowUps) {}
    public record Attention(String kind, String title, String subtitle, String action, UUID refId) {}
    public record Upcoming(UUID bookingId, String reference, String customerName, String eventType, LocalDate date,
                           String hallName, int guests, BigDecimal total, int paidPct, boolean corporate) {}
    public record Today(LocalDate date, NextEvent nextEvent, Kpis kpis, List<Attention> attention,
                        List<AvailabilityService.HallDay> hallsToday, List<Upcoming> upcoming,
                        Map<EnquiryStage, Long> pipeline, List<EnquiryService.WeekCount> enquiriesPerWeek) {}

    @Transactional(readOnly = true)
    public Today today() {
        LocalDate today = LocalDate.now(clock);
        Map<UUID, String> hallNames = halls.findAll().stream().collect(Collectors.toMap(Hall::getId, Hall::getName));
        List<Booking> upcoming = bookingService.upcoming();

        NextEvent next = null;
        if (!upcoming.isEmpty()) {
            Booking b = upcoming.get(0);
            Dues.Summary d = bookingService.dues(b.getId());
            next = new NextEvent(b.getId(), b.getReference(), b.getCustomerName(), b.getEventType(), b.getStartDate(), b.getDays(),
                    hallNames.get(b.getHallId()), b.getGuests(), b.getTotal(), pct(d.paid(), b.getTotal()),
                    vendors.readiness(b.getId()), d.nextDue());
        }

        List<Booking> next90 = upcoming.stream().filter(b -> !b.getStartDate().isBefore(today) && !b.getStartDate().isAfter(today.plusDays(90))).toList();
        List<Payment> monthPays = payments.findByPaidOnBetweenOrderByPaidOnDesc(today.withDayOfMonth(1), today);
        PaymentService.Outstanding out = paymentService.outstanding();
        int busy = availability.busyHallDays(today, today.plusDays(29));
        int hallCount = Math.max(1, (int) halls.countByActiveTrue());
        List<Enquiry> overdueFu = enquiries.overdueFollowUps();

        Kpis kpis = new Kpis(sum(next90, Booking::getTotal), next90.size(), sum(monthPays, Payment::getAmount), monthPays.size(),
                out.totalOutstanding(), out.overdueCount(), (int) Math.round(busy * 100.0 / (hallCount * 30)), busy,
                enquiries.newSince(7), overdueFu.size());

        List<Attention> attention = new ArrayList<>();
        overdueFu.forEach(e -> attention.add(new Attention("FOLLOW_UP", e.getCustomerName(), "Follow-up overdue · " + e.getOwner(), "CALL", e.getId())));
        issues.list(true).stream().filter(i -> i.getPriority() == Issue.Priority.HIGH)
                .forEach(i -> attention.add(new Attention("ISSUE", i.getDescription(), "High-priority issue · " + i.getArea(), "ASSIGN", i.getId())));
        out.rows().stream().filter(PaymentService.DueRow::overdue)
                .forEach(r -> attention.add(new Attention("PAYMENT", r.customerName(), "Instalment overdue · " + r.nextDue().outstanding(), "REMIND", r.bookingId())));

        List<Upcoming> list = upcoming.stream().skip(1).limit(6).map(b -> new Upcoming(b.getId(), b.getReference(), b.getCustomerName(),
                b.getEventType(), b.getStartDate(), hallNames.get(b.getHallId()), b.getGuests(), b.getTotal(),
                pct(payments.sumByBookingId(b.getId()), b.getTotal()), b.isCorporate())).toList();

        return new Today(today, next, kpis, attention, availability.day(today), list, enquiries.pipeline(),
                enquiries.weeklyCounts(12));
    }

    public record MonthRow(YearMonth month, BigDecimal bookedValue, int events, BigDecimal collected) {}

    /** Booked value by event month and cash collected by payment month, for the last N months. OWNER only. */
    @Transactional(readOnly = true)
    public List<MonthRow> monthly(int months) {
        YearMonth now = YearMonth.from(LocalDate.now(clock));
        YearMonth first = now.minusMonths(months - 1L);
        LocalDate from = first.atDay(1);
        LocalDate to = now.atEndOfMonth();
        Map<YearMonth, List<Booking>> byMonth = bookings.findByStartDateBetweenOrderByStartDateAsc(from, to).stream()
                .filter(b -> b.getStatus() != BookingStatus.CANCELLED)
                .collect(Collectors.groupingBy(b -> YearMonth.from(b.getStartDate())));
        Map<YearMonth, BigDecimal> cash = payments.findByPaidOnBetweenOrderByPaidOnDesc(from, to).stream()
                .collect(Collectors.groupingBy(p -> YearMonth.from(p.getPaidOn()),
                        Collectors.reducing(BigDecimal.ZERO, Payment::getAmount, BigDecimal::add)));
        Map<YearMonth, MonthRow> rows = new LinkedHashMap<>();
        for (YearMonth m = first; !m.isAfter(now); m = m.plusMonths(1)) {
            List<Booking> bs = byMonth.getOrDefault(m, List.of());
            rows.put(m, new MonthRow(m, sum(bs, Booking::getTotal), bs.size(), Money.round(cash.getOrDefault(m, BigDecimal.ZERO))));
        }
        return new ArrayList<>(rows.values());
    }

    private static <T> BigDecimal sum(List<T> xs, Function<T, BigDecimal> f) {
        return Money.round(xs.stream().map(f).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static int pct(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() == 0) return 0;
        return part.multiply(BigDecimal.valueOf(100)).divide(whole, 0, RoundingMode.HALF_UP).intValue();
    }
}
