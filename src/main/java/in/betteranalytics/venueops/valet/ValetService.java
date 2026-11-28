package in.betteranalytics.venueops.valet;

import in.betteranalytics.venueops.common.BusinessException;
import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.tenancy.CounterService;
import in.betteranalytics.venueops.tenancy.CurrentTenant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/** Key handover -> QR token -> guest requests car -> driver assigned -> on the way -> at gate -> delivered. */
@Service
public class ValetService {
    private final ValetTicketRepository tickets;
    private final CounterService counters;
    private final CurrentTenant currentTenant;
    private final Clock clock;

    public ValetService(ValetTicketRepository tickets, CounterService counters, CurrentTenant currentTenant, Clock clock) {
        this.tickets = tickets;
        this.counters = counters;
        this.currentTenant = currentTenant;
        this.clock = clock;
    }

    @Transactional
    public ValetTicket checkIn(String car, String plate, String zone, UUID bookingId) {
        String prefix = currentTenant.get().getSlug().replaceAll("[^A-Za-z0-9]", "").toUpperCase();
        prefix = prefix.substring(0, Math.min(4, prefix.length()));
        String token = prefix + "-" + counters.next("valet");
        return tickets.save(new ValetTicket(token, car, plate, zone, bookingId, clock.instant()));
    }

    /** Guest (public QR page) or desk asks for the car. Idempotent. */
    @Transactional
    public ValetTicket request(String token, String gate) {
        ValetTicket t = byToken(token);
        if (t.getStatus() == ValetTicket.Status.DELIVERED) throw new BusinessException("ALREADY_DELIVERED", "Car already handed over");
        if (t.getStatus() == ValetTicket.Status.PARKED) {
            t.setStatus(ValetTicket.Status.REQUESTED);
            t.setRequestedAt(clock.instant());
            t.setGate(gate);
        }
        return t;
    }

    @Transactional
    public ValetTicket assign(String token, String driver) {
        ValetTicket t = byToken(token);
        if (t.getStatus() != ValetTicket.Status.REQUESTED) throw new BusinessException("NOT_REQUESTED", "Ticket is " + t.getStatus());
        t.setDriverName(driver);
        t.setStatus(ValetTicket.Status.ASSIGNED);
        return t;
    }

    @Transactional
    public ValetTicket advance(String token) {
        ValetTicket t = byToken(token);
        try {
            t.setStatus(t.getStatus().next());
        } catch (IllegalStateException e) {
            throw new BusinessException("INVALID_STEP", e.getMessage());
        }
        if (t.getStatus() == ValetTicket.Status.DELIVERED) t.setDeliveredAt(clock.instant());
        return t;
    }

    @Transactional(readOnly = true)
    public ValetTicket byToken(String token) {
        return tickets.findByToken(token.trim().toUpperCase()).orElseThrow(() -> new NotFoundException("Valet ticket", token));
    }

    public record Board(long parked, long waiting, long inMotion, double avgRetrievalMinutes, List<ValetTicket> queue) {}

    @Transactional(readOnly = true)
    public Board board() {
        Instant startOfDay = LocalDate.now(clock).atStartOfDay(clock.getZone()).toInstant();
        List<ValetTicket> delivered = tickets.findByStatusAndDeliveredAtAfter(ValetTicket.Status.DELIVERED, startOfDay);
        double avg = delivered.stream().filter(t -> t.getRequestedAt() != null)
                .mapToLong(t -> Duration.between(t.getRequestedAt(), t.getDeliveredAt()).toSeconds())
                .average().orElse(0) / 60.0;
        List<ValetTicket> queue = tickets.findByStatusInOrderByRequestedAtAsc(
                EnumSet.of(ValetTicket.Status.REQUESTED, ValetTicket.Status.ASSIGNED, ValetTicket.Status.ON_THE_WAY, ValetTicket.Status.AT_GATE));
        long waiting = queue.stream().filter(t -> t.getStatus() == ValetTicket.Status.REQUESTED).count();
        return new Board(tickets.countByStatus(ValetTicket.Status.PARKED), waiting, queue.size() - waiting,
                Math.round(avg * 10) / 10.0, queue);
    }
}
