package in.betteranalytics.venueops.unit;

import in.betteranalytics.venueops.bookings.Dues;
import in.betteranalytics.venueops.bookings.Instalment;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DuesTest {
    final UUID b = UUID.randomUUID();
    final LocalDate today = LocalDate.of(2026, 11, 20);
    final List<Instalment> plan = List.of(
            new Instalment(b, 1, "Advance", today.minusDays(10), new BigDecimal("25000")),
            new Instalment(b, 2, "Second", today.minusDays(1), new BigDecimal("50000")),
            new Instalment(b, 3, "Balance", today.plusDays(20), new BigDecimal("25000")));

    @Test
    void partialPaymentLeavesSecondInstalmentOverdue() {
        var s = Dues.of(plan, new BigDecimal("100000"), new BigDecimal("40000"), today);
        assertThat(s.lines().get(0).state()).isEqualTo(Dues.State.PAID);
        assertThat(s.lines().get(1).state()).isEqualTo(Dues.State.OVERDUE);
        assertThat(s.lines().get(1).outstanding()).isEqualByComparingTo("35000.00");
        assertThat(s.nextDue().seq()).isEqualTo(2);
        assertThat(s.overdue()).isTrue();
        assertThat(s.balance()).isEqualByComparingTo("60000.00");
    }

    @Test
    void fullyPaidHasNoNextDue() {
        var s = Dues.of(plan, new BigDecimal("100000"), new BigDecimal("100000"), today);
        assertThat(s.nextDue()).isNull();
        assertThat(s.overdue()).isFalse();
        assertThat(s.balance()).isEqualByComparingTo("0");
    }
}
