package in.betteranalytics.venueops.bookings;

import in.betteranalytics.venueops.halls.Slot;

import java.time.LocalDate;
import java.util.UUID;

/** Something occupying a hall over a date range: a booking (incl. setup/teardown), a block, or an expo. */
public record Occupancy(String kind, UUID refId, String label, UUID hallId, String section, Slot slot,
                        LocalDate from, LocalDate to) {

    public boolean covers(LocalDate d) {
        return !d.isBefore(from) && !d.isAfter(to);
    }

    public boolean conflictsWith(Occupancy o) {
        if (!hallId.equals(o.hallId)) return false;
        if (to.isBefore(o.from) || o.to.isBefore(from)) return false;
        boolean sectionsClash = section == null || o.section == null || section.equals(o.section);
        return sectionsClash && slot.overlaps(o.slot);
    }
}
