package in.betteranalytics.venueops.delegates;

import in.betteranalytics.venueops.bookings.Booking;
import in.betteranalytics.venueops.bookings.BookingRepository;
import in.betteranalytics.venueops.common.BusinessException;
import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.integration.Notification;
import in.betteranalytics.venueops.integration.NotificationGateway;
import in.betteranalytics.venueops.tenancy.CurrentTenant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class DelegateService {
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final SecureRandom random = new SecureRandom();

    private final DelegateRepository delegates;
    private final BookingRepository bookings;
    private final NotificationGateway notify;
    private final CurrentTenant currentTenant;
    private final Clock clock;

    public DelegateService(DelegateRepository delegates, BookingRepository bookings, NotificationGateway notify,
                           CurrentTenant currentTenant, Clock clock) {
        this.delegates = delegates;
        this.bookings = bookings;
        this.notify = notify;
        this.currentTenant = currentTenant;
        this.clock = clock;
    }

    @Transactional
    public Delegate register(UUID bookingId, String name, String email, String phone, String company, String type) {
        currentTenant.requireConventionModules();
        Booking b = bookings.findById(bookingId).orElseThrow(() -> new NotFoundException("Booking", bookingId));
        if (delegates.countByBookingId(bookingId) >= b.getGuests()) {
            throw new BusinessException("REGISTRATION_FULL", "Registrations have reached the booked capacity of " + b.getGuests());
        }
        Delegate d = delegates.save(new Delegate(bookingId, name, email, phone, company,
                type == null || type.isBlank() ? "DELEGATE" : type.toUpperCase(), newPassCode()));
        if (phone != null) {
            notify.send(new Notification(Notification.Channel.WHATSAPP, phone, "delegate_pass",
                    Map.of("name", name, "pass", d.getPassCode(), "event", b.getCustomerName())));
        }
        return d;
    }

    /** CSV lines: name,email,phone,company,type (header optional). Returns created delegates. */
    @Transactional
    public List<Delegate> importCsv(UUID bookingId, String csv) {
        List<Delegate> out = new ArrayList<>();
        for (String line : csv.split("\\r?\\n")) {
            if (line.isBlank() || line.toLowerCase().startsWith("name,")) continue;
            String[] f = line.split(",", -1);
            String name = f[0].trim();
            if (name.isEmpty()) continue;
            out.add(register(bookingId, name, at(f, 1), at(f, 2), at(f, 3), at(f, 4)));
        }
        return out;
    }

    public record CheckIn(Delegate delegate, boolean alreadyCheckedIn) {}

    /** Idempotent gate scan. */
    @Transactional
    public CheckIn checkIn(String passCode) {
        Delegate d = delegates.findByPassCode(passCode.trim().toUpperCase())
                .orElseThrow(() -> new NotFoundException("Pass", passCode));
        if (d.getCheckedInAt() != null) return new CheckIn(d, true);
        d.setCheckedInAt(clock.instant());
        return new CheckIn(d, false);
    }

    @Transactional(readOnly = true)
    public List<Delegate> list(UUID bookingId) {
        return delegates.findByBookingIdOrderByNameAsc(bookingId);
    }

    public record Stats(long registered, long checkedIn, Map<String, Long> byType) {}

    @Transactional(readOnly = true)
    public Stats stats(UUID bookingId) {
        Map<String, Long> byType = new TreeMap<>();
        for (Delegate d : delegates.findByBookingIdOrderByNameAsc(bookingId)) byType.merge(d.getDelegateType(), 1L, Long::sum);
        return new Stats(delegates.countByBookingId(bookingId), delegates.countByBookingIdAndCheckedInAtIsNotNull(bookingId), byType);
    }

    private String newPassCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder(8);
            for (int i = 0; i < 8; i++) sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            String code = sb.toString();
            if (!delegates.existsByPassCode(code)) return code;
        }
        throw new IllegalStateException("Could not generate a unique pass code");
    }

    private static String at(String[] f, int i) {
        return i < f.length && !f[i].isBlank() ? f[i].trim() : null;
    }
}
