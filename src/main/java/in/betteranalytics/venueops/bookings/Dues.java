package in.betteranalytics.venueops.bookings;

import in.betteranalytics.venueops.common.Money;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Applies payments to instalments in order and reports what is paid, due and overdue. */
public final class Dues {
    private Dues() {}

    public enum State { PAID, DUE, OVERDUE }

    public record Line(int seq, String label, LocalDate dueDate, BigDecimal amount, BigDecimal outstanding, State state) {}

    public record Summary(List<Line> lines, BigDecimal paid, BigDecimal balance, Line nextDue, boolean overdue) {}

    public static Summary of(List<Instalment> instalments, BigDecimal total, BigDecimal paid, LocalDate today) {
        BigDecimal remainingPaid = paid;
        List<Line> lines = new ArrayList<>();
        Line next = null;
        boolean overdue = false;
        for (Instalment i : instalments) {
            BigDecimal covered = remainingPaid.min(i.getAmount()).max(BigDecimal.ZERO);
            remainingPaid = remainingPaid.subtract(covered);
            BigDecimal out = Money.round(i.getAmount().subtract(covered));
            State st = out.signum() == 0 ? State.PAID : i.getDueDate().isBefore(today) ? State.OVERDUE : State.DUE;
            Line l = new Line(i.getSeq(), i.getLabel(), i.getDueDate(), i.getAmount(), out, st);
            lines.add(l);
            if (st != State.PAID && next == null) next = l;
            if (st == State.OVERDUE) overdue = true;
        }
        return new Summary(lines, Money.round(paid), Money.round(total.subtract(paid)), next, overdue);
    }
}
