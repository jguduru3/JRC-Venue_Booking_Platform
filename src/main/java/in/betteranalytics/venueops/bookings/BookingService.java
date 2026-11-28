package in.betteranalytics.venueops.bookings;

import in.betteranalytics.venueops.audit.AuditService;
import in.betteranalytics.venueops.common.BusinessException;
import in.betteranalytics.venueops.common.LineItem;
import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.enquiries.EnquiryService;
import in.betteranalytics.venueops.halls.Hall;
import in.betteranalytics.venueops.halls.HallService;
import in.betteranalytics.venueops.halls.Slot;
import in.betteranalytics.venueops.integration.Notification;
import in.betteranalytics.venueops.integration.NotificationGateway;
import in.betteranalytics.venueops.payments.PaymentRepository;
import in.betteranalytics.venueops.tenancy.CounterService;
import in.betteranalytics.venueops.settings.VenuePolicy;
import in.betteranalytics.venueops.settings.VenuePolicyService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class BookingService {
    private final BookingRepository bookings;
    private final InstalmentRepository instalments;
    private final PaymentRepository payments;
    private final HallService halls;
    private final AvailabilityService availability;
    private final PricingService pricing;
    private final EnquiryService enquiries;
    private final CounterService counters;
    private final NotificationGateway notify;
    private final AuditService audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final VenuePolicyService policies;

    public BookingService(BookingRepository bookings, InstalmentRepository instalments, PaymentRepository payments,
                          HallService halls, AvailabilityService availability, PricingService pricing,
                          EnquiryService enquiries, CounterService counters, NotificationGateway notify,
                          AuditService audit, ApplicationEventPublisher events, Clock clock, VenuePolicyService policies) {
        this.bookings = bookings;
        this.instalments = instalments;
        this.payments = payments;
        this.halls = halls;
        this.availability = availability;
        this.pricing = pricing;
        this.enquiries = enquiries;
        this.counters = counters;
        this.notify = notify;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
        this.policies = policies;
    }

    public record NewBooking(UUID enquiryId, String customerName, String customerPhone, String customerEmail,
                             String eventType, UUID hallId, String sectionCode, Slot slot, LocalDate startDate,
                             int days, int setupDays, int teardownDays, int guests, PackageType packageType,
                             List<LineItem> lineItems, boolean corporate, String companyName, String gstin) {}

    /** What confirming would cost and schedule, and what it would clash with. Saves nothing. */
    public record Estimate(PricingService.Pricing pricing, List<PaymentSchedule.Due> schedule, List<Occupancy> clashes,
                           int capacity) {}

    @Transactional(readOnly = true)
    public Estimate estimate(NewBooking r) {
        LocalDate today = LocalDate.now(clock);
        validateDates(r, today);
        Hall hall = halls.get(r.hallId());
        int capacity = sectionCapacity(hall, r.sectionCode());
        VenuePolicy policy = policies.current();
        PricingService.Pricing price = priceFor(policy, hall, r);
        return new Estimate(price, PaymentSchedule.build(policy, price.total(), today, r.startDate()),
                availability.clashes(occupancy(hall, r), null), capacity);
    }

    @Transactional
    public Booking confirm(NewBooking r) {
        LocalDate today = LocalDate.now(clock);
        validateDates(r, today);
        Hall hall = halls.get(r.hallId());
        int capacity = sectionCapacity(hall, r.sectionCode());
        if (r.guests() > capacity) {
            throw new BusinessException("OVER_CAPACITY", "Guest count " + r.guests() + " exceeds capacity " + capacity);
        }

        List<Occupancy> clash = availability.clashes(occupancy(hall, r), null);
        if (!clash.isEmpty()) {
            String with = clash.stream().map(o -> o.label() + " (" + o.from() + ")").collect(Collectors.joining(", "));
            throw new BusinessException("DATE_CLASH", hall.getName() + " is not available: " + with);
        }

        List<LineItem> lines = r.lineItems() == null ? List.of() : r.lineItems();
        VenuePolicy policy = policies.current();
        PricingService.Pricing price = priceFor(policy, hall, r);

        Booking b = new Booking(String.format("BK-%05d", counters.next("booking")), r.customerName(), r.customerPhone(),
                r.eventType(), hall.getId(), blankToNull(r.sectionCode()), r.slot(), r.startDate(), r.days(), r.guests(), r.packageType());
        b.setCustomerEmail(r.customerEmail());
        b.setSetupDays(r.setupDays());
        b.setTeardownDays(r.teardownDays());
        b.setLineItems(lines);
        b.setCorporate(r.corporate());
        b.setCompanyName(r.companyName());
        b.setGstin(blankToNull(r.gstin()));
        b.applyPricing(price);
        b.setPolicy(policy);
        b.setEnquiryId(r.enquiryId());
        bookings.save(b);

        for (PaymentSchedule.Due d : PaymentSchedule.build(policy, price.total(), today, r.startDate())) {
            instalments.save(new Instalment(b.getId(), d.seq(), d.label(), d.dueDate(), d.amount()));
        }
        if (r.enquiryId() != null) enquiries.markWon(r.enquiryId(), b.getId());

        events.publishEvent(new BookingConfirmedEvent(b.getId()));
        audit.record("BOOKING_CONFIRMED", "Booking", b.getId(), b.getReference() + " " + hall.getName() + " " + r.startDate() + " total " + price.total());
        notify.send(new Notification(Notification.Channel.WHATSAPP, b.getCustomerPhone(), "booking_confirmed",
                Map.of("name", b.getCustomerName(), "ref", b.getReference(), "date", r.startDate().toString(),
                        "hall", hall.getName(), "total", price.total().toPlainString())));
        return b;
    }

    private static void validateDates(NewBooking r, LocalDate today) {
        if (r.startDate().isBefore(today)) throw new BusinessException("DATE_IN_PAST", "Event date is in the past");
        if (r.days() < 1 || r.days() > 30) throw new IllegalArgumentException("days must be 1..30");
        if (r.guests() < 1) throw new IllegalArgumentException("guests must be positive");
    }

    /** Capacity of the whole hall, or of one section of a splittable hall (rejects unknown sections). */
    private static int sectionCapacity(Hall hall, String section) {
        if (section == null || section.isBlank()) return hall.getCapacity();
        if (!hall.sections().contains(section)) {
            throw new IllegalArgumentException(hall.getName() + " has no section " + section);
        }
        return hall.getCapacity() / hall.sections().size();
    }

    private static Occupancy occupancy(Hall hall, NewBooking r) {
        return new Occupancy("BOOKING", null, r.customerName(), hall.getId(), blankToNull(r.sectionCode()), r.slot(),
                r.startDate().minusDays(r.setupDays()), r.startDate().plusDays(r.days() - 1L + r.teardownDays()));
    }

    private PricingService.Pricing priceFor(VenuePolicy policy, Hall hall, NewBooking r) {
        return pricing.price(policy, new PricingService.RentBasis(hall.getBaseRent(), r.slot(),
                blankToNull(r.sectionCode()) != null, r.days(), r.setupDays() + r.teardownDays()), r.packageType(),
                r.lineItems() == null ? List.of() : r.lineItems());
    }

    @Transactional(readOnly = true)
    public Booking get(UUID id) {
        return bookings.findById(id).orElseThrow(() -> new NotFoundException("Booking", id));
    }

    @Transactional(readOnly = true)
    public List<Booking> list(LocalDate from, LocalDate to) {
        return bookings.findByStartDateBetweenOrderByStartDateAsc(from, to);
    }

    @Transactional(readOnly = true)
    public List<Booking> upcoming() {
        return bookings.findByStatusAndStartDateGreaterThanEqualOrderByStartDateAsc(BookingStatus.CONFIRMED,
                LocalDate.now(clock).minusDays(30)).stream()
                .filter(b -> !b.endDate().isBefore(LocalDate.now(clock)))
                .toList();
    }

    @Transactional(readOnly = true)
    public Dues.Summary dues(UUID bookingId) {
        Booking b = get(bookingId);
        return Dues.of(instalments.findByBookingIdOrderBySeqAsc(bookingId), b.getTotal(),
                payments.sumByBookingId(bookingId), LocalDate.now(clock));
    }

    @Transactional
    public Booking cancel(UUID id, String reason) {
        Booking b = get(id);
        if (b.getStatus() != BookingStatus.CONFIRMED) {
            throw new BusinessException("NOT_CANCELLABLE", "Booking is " + b.getStatus());
        }
        BigDecimal paid = payments.sumByBookingId(id);
        VenuePolicy terms = b.getPolicy() != null ? b.getPolicy() : policies.current();
        BigDecimal refund = CancellationPolicy.refund(terms, paid, LocalDate.now(clock), b.getStartDate());
        b.cancel(clock.instant(), reason, refund);
        audit.record("BOOKING_CANCELLED", "Booking", id, b.getReference() + " refund " + refund + " reason " + reason);
        notify.send(new Notification(Notification.Channel.WHATSAPP, b.getCustomerPhone(), "booking_cancelled",
                Map.of("ref", b.getReference(), "refund", refund.toPlainString())));
        return b;
    }

    @Transactional
    public Booking complete(UUID id) {
        Booking b = get(id);
        if (b.getStatus() != BookingStatus.CONFIRMED) throw new BusinessException("NOT_CONFIRMED", "Booking is " + b.getStatus());
        b.setStatus(BookingStatus.COMPLETED);
        audit.record("BOOKING_COMPLETED", "Booking", id, b.getReference());
        return b;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
