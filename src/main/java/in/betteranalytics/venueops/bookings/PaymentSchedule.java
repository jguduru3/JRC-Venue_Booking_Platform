package in.betteranalytics.venueops.bookings;

import in.betteranalytics.venueops.common.Money;
import in.betteranalytics.venueops.settings.VenuePolicy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Advance on confirmation, second instalment and balance before the event, per the venue's policy (never earlier than today). */
public final class PaymentSchedule {
    private PaymentSchedule() {}

    public record Due(int seq, String label, LocalDate dueDate, BigDecimal amount) {}

    public static List<Due> build(VenuePolicy policy, BigDecimal total, LocalDate today, LocalDate eventDate) {
        BigDecimal first = Money.percent(total, policy.advancePct());
        BigDecimal second = Money.percent(total, policy.secondPct());
        BigDecimal last = Money.round(total.subtract(first).subtract(second));
        int balancePct = 100 - policy.advancePct() - policy.secondPct();
        return List.of(
                new Due(1, "Advance (" + policy.advancePct() + "%)", today, first),
                new Due(2, "Second instalment (" + policy.secondPct() + "%)", max(today, eventDate.minusDays(policy.secondDueDaysBefore())), second),
                new Due(3, "Balance (" + balancePct + "%)", max(today, eventDate.minusDays(policy.balanceDueDaysBefore())), last));
    }

    private static LocalDate max(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }
}
