package in.betteranalytics.venueops.common;

import java.time.LocalDate;

/** Indian financial year runs 1 April – 31 March, written "2026-27". */
public final class IndianFinancialYear {
    private IndianFinancialYear() {}

    public static String of(LocalDate d) {
        int start = d.getMonthValue() >= 4 ? d.getYear() : d.getYear() - 1;
        return start + "-" + String.format("%02d", (start + 1) % 100);
    }
}
