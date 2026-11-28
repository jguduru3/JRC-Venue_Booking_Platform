package in.betteranalytics.venueops.settings;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/**
 * A venue's commercial rules. Immutable and always valid: the constructor rejects inconsistent rules.
 * Percentages are whole numbers (25 = 25%). Defaults are the approved UI's numbers.
 *
 * @param cancellationTiers   refund of the amount paid, by notice given; stored longest notice first and must include 0 days
 * @param advancePct          first instalment, due on confirmation
 * @param secondPct           second instalment, due {@code secondDueDaysBefore} days before the event; the balance is the rest
 * @param balanceDueDaysBefore balance due this many days before the event (closer to the event than the second instalment)
 * @param halfDayRentPct      rent for a morning/evening slot as % of the day rent
 * @param sectionRentPct      rent for one section of a splittable hall as % of the whole hall
 * @param setupDayRentPct     rent for each setup/teardown day as % of the (section-adjusted) day rent
 * @param inHouseDiscountPct  discount on services for the all-in-house package
 */
public record VenuePolicy(List<RefundTier> cancellationTiers, int advancePct, int secondPct, int secondDueDaysBefore,
                          int balanceDueDaysBefore, int halfDayRentPct, int sectionRentPct, int setupDayRentPct,
                          int inHouseDiscountPct) {

    /** Cancelling with at least {@code minDaysBefore} days' notice refunds {@code refundPct}% of what was paid. */
    public record RefundTier(int minDaysBefore, int refundPct) {}

    public VenuePolicy {
        if (cancellationTiers == null || cancellationTiers.isEmpty()) {
            throw new IllegalArgumentException("At least one cancellation tier is required");
        }
        for (RefundTier t : cancellationTiers) {
            if (t.minDaysBefore() < 0) throw new IllegalArgumentException("Cancellation tier days must be 0 or more");
            if (t.refundPct() < 0 || t.refundPct() > 100) throw new IllegalArgumentException("A refund must be 0 to 100%");
        }
        if (new HashSet<>(cancellationTiers.stream().map(RefundTier::minDaysBefore).toList()).size() != cancellationTiers.size()) {
            throw new IllegalArgumentException("Cancellation tier days must be distinct");
        }
        cancellationTiers = cancellationTiers.stream()
                .sorted(Comparator.comparingInt(RefundTier::minDaysBefore).reversed()).toList();
        if (cancellationTiers.get(cancellationTiers.size() - 1).minDaysBefore() != 0) {
            throw new IllegalArgumentException("Cancellation tiers must include a 0 days tier (cancelling right before the event)");
        }
        for (int i = 1; i < cancellationTiers.size(); i++) {
            if (cancellationTiers.get(i).refundPct() > cancellationTiers.get(i - 1).refundPct()) {
                throw new IllegalArgumentException("A refund cannot grow as the event gets closer");
            }
        }
        if (advancePct < 0 || secondPct < 0 || advancePct + secondPct > 100) {
            throw new IllegalArgumentException("Advance and second instalment together cannot exceed 100%");
        }
        if (balanceDueDaysBefore < 0 || secondDueDaysBefore < balanceDueDaysBefore) {
            throw new IllegalArgumentException("The balance must fall due on or after the second instalment, and not after the event");
        }
        requirePct("Half-day rent", halfDayRentPct, 1);
        requirePct("Section rent", sectionRentPct, 1);
        requirePct("Setup-day rent", setupDayRentPct, 0);
        requirePct("In-house discount", inHouseDiscountPct, 0);
    }

    private static void requirePct(String what, int pct, int min) {
        if (pct < min || pct > 100) throw new IllegalArgumentException(what + " must be " + min + " to 100%");
    }

    public static VenuePolicy defaults() {
        return new VenuePolicy(List.of(new RefundTier(60, 90), new RefundTier(30, 50), new RefundTier(7, 25), new RefundTier(0, 0)),
                25, 50, 30, 3, 60, 55, 50, 8);
    }

    /** Refund % for a cancellation {@code daysBefore} days ahead of the event (negative = on or after the event). */
    public int refundPctFor(long daysBefore) {
        if (daysBefore < 0) return 0;
        return cancellationTiers.stream().filter(t -> daysBefore >= t.minDaysBefore())
                .findFirst().map(RefundTier::refundPct).orElse(0);
    }
}
