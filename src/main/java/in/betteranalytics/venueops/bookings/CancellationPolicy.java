package in.betteranalytics.venueops.bookings;

import in.betteranalytics.venueops.common.Money;
import in.betteranalytics.venueops.settings.VenuePolicy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Refund of the amount paid, by the venue's cancellation tiers (days of notice before the event). */
public final class CancellationPolicy {
    private CancellationPolicy() {}

    public static BigDecimal refund(VenuePolicy policy, BigDecimal paid, LocalDate today, LocalDate eventDate) {
        return Money.percent(paid, policy.refundPctFor(ChronoUnit.DAYS.between(today, eventDate)));
    }
}
