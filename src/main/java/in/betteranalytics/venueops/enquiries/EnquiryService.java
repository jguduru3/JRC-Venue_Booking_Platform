package in.betteranalytics.venueops.enquiries;

import in.betteranalytics.venueops.audit.AuditService;
import in.betteranalytics.venueops.common.BusinessException;
import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.integration.Notification;
import in.betteranalytics.venueops.integration.NotificationGateway;
import in.betteranalytics.venueops.security.CurrentUser;
import in.betteranalytics.venueops.security.Roles;
import in.betteranalytics.venueops.users.AppUser;
import in.betteranalytics.venueops.users.AppUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class EnquiryService {
    static final Set<EnquiryStage> OPEN = Set.of(EnquiryStage.NEW, EnquiryStage.CONTACTED, EnquiryStage.FOLLOW_UP, EnquiryStage.INTERESTED);

    private final EnquiryRepository enquiries;
    private final EnquiryLogRepository logs;
    private final AppUserRepository users;
    private final NotificationGateway notify;
    private final AuditService audit;
    private final Clock clock;

    public EnquiryService(EnquiryRepository enquiries, EnquiryLogRepository logs, AppUserRepository users,
                          NotificationGateway notify, AuditService audit, Clock clock) {
        this.enquiries = enquiries;
        this.logs = logs;
        this.users = users;
        this.notify = notify;
        this.audit = audit;
        this.clock = clock;
    }

    public record NewEnquiry(String customerName, String phone, String email, String eventType, LocalDate eventDate,
                             Integer guests, EnquirySource source, String owner, UUID hallId,
                             boolean corporate, String companyName, String gstin, String notes) {}

    @Transactional
    public Enquiry create(NewEnquiry n) {
        Enquiry e = new Enquiry(n.customerName(), n.phone(), n.eventType(), n.source());
        e.setEmail(n.email());
        e.setEventDate(n.eventDate());
        e.setGuests(n.guests());
        e.setHallId(n.hallId());
        e.setCorporate(n.corporate());
        e.setCompanyName(n.companyName());
        e.setGstin(n.gstin());
        e.setNotes(n.notes());
        e.setOwner(n.owner() != null && !n.owner().isBlank() ? n.owner() : assignOwner());
        e.setFollowUpOn(today());
        enquiries.save(e);
        logs.save(new EnquiryLog(e.getId(), "Enquiry captured via " + n.source() + ", assigned to " + e.getOwner(), CurrentUser.name()));
        notify.send(new Notification(Notification.Channel.WHATSAPP, e.getPhone(), "enquiry_ack",
                Map.of("name", e.getCustomerName(), "owner", String.valueOf(e.getOwner()))));
        return e;
    }

    /** Least-loaded active coordinator, else manager, else unassigned. */
    String assignOwner() {
        List<AppUser> staff = users.findAllByOrderByNameAsc().stream()
                .filter(AppUser::isActive)
                .filter(u -> u.getRole().equals(Roles.COORDINATOR))
                .toList();
        if (staff.isEmpty()) {
            staff = users.findAllByOrderByNameAsc().stream().filter(AppUser::isActive)
                    .filter(u -> u.getRole().equals(Roles.MANAGER)).toList();
        }
        return staff.stream()
                .min(Comparator.comparingLong((AppUser u) -> enquiries.countOpenByOwner(u.getName())))
                .map(AppUser::getName).orElse(null);
    }

    @Transactional(readOnly = true)
    public Enquiry get(UUID id) {
        return enquiries.findById(id).orElseThrow(() -> new NotFoundException("Enquiry", id));
    }

    @Transactional(readOnly = true)
    public List<Enquiry> list(EnquiryStage stage) {
        return stage == null ? enquiries.findAllByOrderByCreatedAtDesc() : enquiries.findByStageOrderByCreatedAtDesc(stage);
    }

    @Transactional(readOnly = true)
    public List<EnquiryLog> history(UUID id) {
        return logs.findByEnquiryIdOrderByCreatedAtAsc(id);
    }

    @Transactional
    public Enquiry advance(UUID id) {
        Enquiry e = get(id);
        if (!e.getStage().isOpen()) throw new BusinessException("ENQUIRY_CLOSED", "Enquiry is already " + e.getStage());
        if (e.getStage() == EnquiryStage.INTERESTED) {
            throw new BusinessException("CONFIRM_VIA_BOOKING", "Confirm a booking to mark this enquiry as won");
        }
        EnquiryStage from = e.getStage();
        e.setStage(from.next());
        e.setFollowUpOn(today().plusDays(2));
        logs.save(new EnquiryLog(id, "Stage " + from + " -> " + e.getStage(), CurrentUser.name()));
        return e;
    }

    @Transactional
    public Enquiry logCall(UUID id, String note) {
        Enquiry e = get(id);
        if (!e.getStage().isOpen()) throw new BusinessException("ENQUIRY_CLOSED", "Enquiry is already " + e.getStage());
        if (e.getStage() == EnquiryStage.NEW) e.setStage(EnquiryStage.CONTACTED);
        e.setFollowUpOn(today().plusDays(2));
        logs.save(new EnquiryLog(id, note == null || note.isBlank() ? "Call logged" : note, CurrentUser.name()));
        return e;
    }

    @Transactional
    public Enquiry scheduleFollowUp(UUID id, LocalDate date) {
        Enquiry e = get(id);
        e.setFollowUpOn(date);
        logs.save(new EnquiryLog(id, "Follow-up set for " + date, CurrentUser.name()));
        return e;
    }

    @Transactional
    public Enquiry markLost(UUID id, String reason) {
        Enquiry e = get(id);
        if (!e.getStage().isOpen()) throw new BusinessException("ENQUIRY_CLOSED", "Enquiry is already " + e.getStage());
        e.setStage(EnquiryStage.LOST);
        e.setLostReason(reason);
        e.setFollowUpOn(null);
        logs.save(new EnquiryLog(id, "Lost: " + reason, CurrentUser.name()));
        audit.record("ENQUIRY_LOST", "Enquiry", id, reason);
        return e;
    }

    /** Called by the booking module in the same transaction. */
    @Transactional
    public void markWon(UUID id, UUID bookingId) {
        Enquiry e = get(id);
        if (e.getStage() == EnquiryStage.LOST) throw new BusinessException("ENQUIRY_LOST", "Enquiry was marked lost");
        e.setStage(EnquiryStage.WON);
        e.setBookingId(bookingId);
        e.setFollowUpOn(null);
        logs.save(new EnquiryLog(id, "Booking confirmed", CurrentUser.name()));
    }

    @Transactional(readOnly = true)
    public List<Enquiry> overdueFollowUps() {
        return enquiries.findByStageInAndFollowUpOnBefore(OPEN, today());
    }

    @Transactional(readOnly = true)
    public List<Enquiry> dueToday() {
        return enquiries.findByStageInAndFollowUpOn(OPEN, today());
    }

    @Transactional(readOnly = true)
    public Map<EnquiryStage, Long> pipeline() {
        Map<EnquiryStage, Long> m = new EnumMap<>(EnquiryStage.class);
        for (EnquiryStage s : EnquiryStage.values()) m.put(s, enquiries.countByStage(s));
        return m;
    }

    @Transactional(readOnly = true)
    public long newSince(int days) {
        return enquiries.countByCreatedAtAfter(clock.instant().minus(days, ChronoUnit.DAYS));
    }

    public record WeekCount(LocalDate weekStart, long count) {}

    /**
     * Enquiries per 7-day window for the last {@code weeks} windows, oldest first. The last window starts six days
     * before today and is open-ended, so it always includes everything created "this week".
     */
    @Transactional(readOnly = true)
    public List<WeekCount> weeklyCounts(int weeks) {
        List<WeekCount> out = new java.util.ArrayList<>();
        for (int i = weeks - 1; i >= 0; i--) {
            LocalDate start = today().minusDays(7L * i + 6);
            java.time.Instant from = start.atStartOfDay(in.betteranalytics.venueops.common.AppClock.IST).toInstant();
            long n = i == 0 ? enquiries.countByCreatedAtGreaterThanEqual(from)
                    : enquiries.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(from,
                        start.plusDays(7).atStartOfDay(in.betteranalytics.venueops.common.AppClock.IST).toInstant());
            out.add(new WeekCount(start, n));
        }
        return out;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
