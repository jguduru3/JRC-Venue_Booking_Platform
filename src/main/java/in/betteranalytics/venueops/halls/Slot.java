package in.betteranalytics.venueops.halls;

/** Booking granularity within a day. FULL_DAY clashes with everything; MORNING and EVENING can share a day. */
public enum Slot {
    FULL_DAY, MORNING, EVENING;

    public boolean overlaps(Slot other) {
        return this == FULL_DAY || other == FULL_DAY || this == other;
    }
}
