package in.betteranalytics.venueops.bookings;

import in.betteranalytics.venueops.expo.Expo;
import in.betteranalytics.venueops.expo.ExpoRepository;
import in.betteranalytics.venueops.halls.DateBlock;
import in.betteranalytics.venueops.halls.DateBlockRepository;
import in.betteranalytics.venueops.halls.Hall;
import in.betteranalytics.venueops.halls.HallRepository;
import in.betteranalytics.venueops.halls.Slot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AvailabilityService {
    static final int LOOK_BACK_DAYS = 40;

    private final BookingRepository bookings;
    private final DateBlockRepository blocks;
    private final ExpoRepository expos;
    private final HallRepository halls;

    public AvailabilityService(BookingRepository bookings, DateBlockRepository blocks, ExpoRepository expos, HallRepository halls) {
        this.bookings = bookings;
        this.blocks = blocks;
        this.expos = expos;
        this.halls = halls;
    }

    @Transactional(readOnly = true)
    public List<Occupancy> occupancies(LocalDate from, LocalDate to) {
        List<Occupancy> out = new ArrayList<>();
        for (Booking b : bookings.findConfirmedStartingBetween(from.minusDays(LOOK_BACK_DAYS), to.plusDays(LOOK_BACK_DAYS))) {
            Occupancy o = new Occupancy("BOOKING", b.getId(), b.getCustomerName() + " · " + b.getEventType(), b.getHallId(),
                    b.getSectionCode(), b.getSlot(), b.occupiedFrom(), b.occupiedTo());
            if (!o.to().isBefore(from) && !o.from().isAfter(to)) out.add(o);
        }
        for (DateBlock d : blocks.findByBlockDateBetween(from, to)) {
            out.add(new Occupancy("BLOCK", d.getId(), "Blocked: " + (d.getReason() == null ? "" : d.getReason()),
                    d.getHallId(), null, d.getSlot(), d.getBlockDate(), d.getBlockDate()));
        }
        for (Expo e : expos.findByStartDateBetween(from.minusDays(LOOK_BACK_DAYS), to)) {
            Occupancy o = new Occupancy("EXPO", e.getId(), e.getName(), e.getHallId(), null, Slot.FULL_DAY, e.getStartDate(), e.endDate());
            if (!o.to().isBefore(from)) out.add(o);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<Occupancy> clashes(Occupancy candidate, UUID ignoreRefId) {
        return occupancies(candidate.from(), candidate.to()).stream()
                .filter(o -> ignoreRefId == null || !o.refId().equals(ignoreRefId))
                .filter(candidate::conflictsWith)
                .toList();
    }

    public record HallDay(UUID hallId, String hallName, int capacity, boolean free, List<Occupancy> occupancies) {}

    @Transactional(readOnly = true)
    public List<HallDay> day(LocalDate date) {
        List<Occupancy> occ = occupancies(date, date);
        List<HallDay> out = new ArrayList<>();
        for (Hall h : halls.findByActiveTrueOrderBySortOrderAsc()) {
            List<Occupancy> mine = occ.stream().filter(o -> o.hallId().equals(h.getId()) && o.covers(date)).toList();
            out.add(new HallDay(h.getId(), h.getName(), h.getCapacity(), mine.isEmpty(), mine));
        }
        return out;
    }

    /** Hall-days with any occupancy in [from, to], across active halls. */
    @Transactional(readOnly = true)
    public int busyHallDays(LocalDate from, LocalDate to) {
        List<Occupancy> occ = occupancies(from, to);
        int n = 0;
        for (Hall h : halls.findByActiveTrueOrderBySortOrderAsc()) {
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                LocalDate day = d;
                if (occ.stream().anyMatch(o -> o.hallId().equals(h.getId()) && o.covers(day))) n++;
            }
        }
        return n;
    }
}
