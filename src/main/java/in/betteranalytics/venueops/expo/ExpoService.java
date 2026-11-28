package in.betteranalytics.venueops.expo;

import in.betteranalytics.venueops.audit.AuditService;
import in.betteranalytics.venueops.bookings.AvailabilityService;
import in.betteranalytics.venueops.bookings.Occupancy;
import in.betteranalytics.venueops.common.BusinessException;
import in.betteranalytics.venueops.common.Money;
import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.halls.HallService;
import in.betteranalytics.venueops.halls.Slot;
import in.betteranalytics.venueops.payments.Invoice;
import in.betteranalytics.venueops.payments.InvoiceService;
import in.betteranalytics.venueops.payments.Payment;
import in.betteranalytics.venueops.payments.PaymentMode;
import in.betteranalytics.venueops.payments.PaymentRepository;
import in.betteranalytics.venueops.payments.PaymentService;
import in.betteranalytics.venueops.tenancy.CurrentTenant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class ExpoService {
    private final ExpoRepository expos;
    private final StallRepository stalls;
    private final HallService halls;
    private final AvailabilityService availability;
    private final InvoiceService invoices;
    private final PaymentService payments;
    private final PaymentRepository paymentRepo;
    private final CurrentTenant currentTenant;
    private final AuditService audit;
    private final Clock clock;

    public ExpoService(ExpoRepository expos, StallRepository stalls, HallService halls, AvailabilityService availability,
                       InvoiceService invoices, PaymentService payments, PaymentRepository paymentRepo,
                       CurrentTenant currentTenant, AuditService audit, Clock clock) {
        this.expos = expos;
        this.stalls = stalls;
        this.halls = halls;
        this.availability = availability;
        this.invoices = invoices;
        this.payments = payments;
        this.paymentRepo = paymentRepo;
        this.currentTenant = currentTenant;
        this.audit = audit;
        this.clock = clock;
    }

    /** Creates the expo and a rows × cols grid of stalls (A1, A2 … B1 …). */
    @Transactional
    public Expo create(String name, UUID hallId, LocalDate start, int days, boolean venueRun,
                       int rows, int cols, int sizeSqft, BigDecimal price) {
        currentTenant.requireConventionModules();
        halls.get(hallId);
        if (rows < 1 || rows > 26 || cols < 1 || cols > 40) throw new IllegalArgumentException("rows 1..26, cols 1..40");
        Occupancy candidate = new Occupancy("EXPO", null, name, hallId, null, Slot.FULL_DAY, start, start.plusDays(days - 1L));
        if (!availability.clashes(candidate, null).isEmpty()) {
            throw new BusinessException("DATE_CLASH", "The hall is not free for these dates");
        }
        Expo e = expos.save(new Expo(name, hallId, start, days, venueRun));
        for (int r = 0; r < rows; r++) {
            for (int c = 1; c <= cols; c++) {
                stalls.save(new Stall(e.getId(), (char) ('A' + r) + String.valueOf(c), sizeSqft, Money.round(price)));
            }
        }
        audit.record("EXPO_CREATED", "Expo", e.getId(), name + " " + rows * cols + " stalls");
        return e;
    }

    @Transactional(readOnly = true)
    public List<Expo> list() {
        return expos.findAllByOrderByStartDateAsc();
    }

    @Transactional(readOnly = true)
    public List<Stall> stalls(UUID expoId) {
        return stalls.findByExpoIdOrderByCodeAsc(expoId).stream()
                .sorted(Comparator.comparing((Stall s) -> s.getCode().charAt(0))
                        .thenComparingInt(s -> Integer.parseInt(s.getCode().substring(1))))
                .toList();
    }

    @Transactional
    public Stall hold(UUID stallId, String exhibitor, String phone, String gstin, int holdDays) {
        Stall s = stall(stallId);
        if (s.getStatus() != Stall.Status.FREE) throw new BusinessException("STALL_TAKEN", "Stall " + s.getCode() + " is " + s.getStatus());
        s.hold(exhibitor, phone, gstin, LocalDate.now(clock).plusDays(Math.max(1, holdDays)));
        audit.record("STALL_HELD", "Stall", stallId, s.getCode() + " " + exhibitor);
        return s;
    }

    @Transactional
    public Stall confirm(UUID stallId, BigDecimal powerKw, String furniture) {
        Stall s = stall(stallId);
        if (s.getStatus() != Stall.Status.HOLD) throw new BusinessException("STALL_NOT_HELD", "Hold the stall for an exhibitor first");
        s.setStatus(Stall.Status.BOOKED);
        s.setPowerKw(powerKw);
        s.setFurniture(furniture);
        Expo e = expos.findById(s.getExpoId()).orElseThrow();
        Invoice inv = invoices.issueForStall(s.getId(), s.getExhibitorName(), s.getExhibitorGstin(),
                "Stall " + s.getCode() + " · " + e.getName(), s.getPrice());
        s.setInvoiceId(inv.getId());
        audit.record("STALL_BOOKED", "Stall", stallId, s.getCode() + " " + s.getExhibitorName());
        return s;
    }

    @Transactional
    public Stall release(UUID stallId) {
        Stall s = stall(stallId);
        if (s.getStatus() == Stall.Status.BOOKED) throw new BusinessException("STALL_INVOICED", "Booked stalls must be cancelled by the owner via credit note");
        s.release();
        return s;
    }

    @Transactional
    public Payment pay(UUID stallId, BigDecimal amount, PaymentMode mode, String ref) {
        Stall s = stall(stallId);
        if (s.getStatus() != Stall.Status.BOOKED) throw new BusinessException("STALL_NOT_BOOKED", "Confirm the stall before taking payment");
        BigDecimal total = Money.round(s.getPrice().add(Money.gst(s.getPrice())));
        BigDecimal due = total.subtract(paymentRepo.sumByStallId(stallId));
        if (amount.compareTo(due) > 0) throw new BusinessException("OVERPAYMENT", "Amount exceeds balance " + due);
        return payments.recordForStall(stallId, amount, mode, ref);
    }

    /** Releases holds past their expiry (scheduled job). */
    @Transactional
    public int releaseExpiredHolds() {
        List<Stall> expired = stalls.findByStatusAndHeldUntilBefore(Stall.Status.HOLD, LocalDate.now(clock));
        expired.forEach(Stall::release);
        return expired.size();
    }

    public record Summary(UUID expoId, String name, int total, int booked, int held, int free,
                          BigDecimal revenueInclGst, BigDecimal collected) {}

    @Transactional(readOnly = true)
    public Summary summary(UUID expoId) {
        Expo e = expos.findById(expoId).orElseThrow(() -> new NotFoundException("Expo", expoId));
        List<Stall> all = stalls.findByExpoIdOrderByCodeAsc(expoId);
        BigDecimal revenue = BigDecimal.ZERO;
        BigDecimal collected = BigDecimal.ZERO;
        int booked = 0, held = 0;
        for (Stall s : all) {
            if (s.getStatus() == Stall.Status.BOOKED) {
                booked++;
                revenue = revenue.add(s.getPrice().add(Money.gst(s.getPrice())));
                collected = collected.add(paymentRepo.sumByStallId(s.getId()));
            } else if (s.getStatus() == Stall.Status.HOLD) {
                held++;
            }
        }
        return new Summary(expoId, e.getName(), all.size(), booked, held, all.size() - booked - held,
                Money.round(revenue), Money.round(collected));
    }

    private Stall stall(UUID id) {
        return stalls.findById(id).orElseThrow(() -> new NotFoundException("Stall", id));
    }
}
