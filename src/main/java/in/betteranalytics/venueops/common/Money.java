package in.betteranalytics.venueops.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
    public static final BigDecimal GST_RATE = new BigDecimal("0.18");
    public static final BigDecimal HUNDRED = new BigDecimal("100");

    private Money() {}

    public static BigDecimal round(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal percent(BigDecimal base, int pct) {
        return round(base.multiply(BigDecimal.valueOf(pct)).divide(HUNDRED, 4, RoundingMode.HALF_UP));
    }

    public static BigDecimal gst(BigDecimal taxable) {
        return round(taxable.multiply(GST_RATE));
    }

    public static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2);
    }
}
