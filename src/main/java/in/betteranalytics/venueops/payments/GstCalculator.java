package in.betteranalytics.venueops.payments;

import in.betteranalytics.venueops.common.Money;

import java.math.BigDecimal;

/**
 * 18% GST on event services (SAC 9963/9997). Same state as the venue -> CGST 9% + SGST 9%;
 * buyer registered in another state (GSTIN prefix) -> IGST 18%.
 */
public final class GstCalculator {
    private GstCalculator() {}

    public record Split(BigDecimal taxable, BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal total) {}

    public static String stateOf(String gstin, String fallbackState) {
        return gstin != null && gstin.length() >= 2 ? gstin.substring(0, 2) : fallbackState;
    }

    public static Split split(BigDecimal taxable, String venueState, String buyerState) {
        BigDecimal t = Money.round(taxable);
        BigDecimal gst = Money.gst(t);
        if (venueState.equals(buyerState)) {
            BigDecimal half = Money.round(gst.divide(BigDecimal.valueOf(2)));
            BigDecimal other = Money.round(gst.subtract(half));
            return new Split(t, half, other, Money.zero(), Money.round(t.add(gst)));
        }
        return new Split(t, Money.zero(), Money.zero(), gst, Money.round(t.add(gst)));
    }
}
