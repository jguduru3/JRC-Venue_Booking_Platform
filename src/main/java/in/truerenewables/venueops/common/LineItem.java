package in.truerenewables.venueops.common;

import java.math.BigDecimal;

/** A priced line on a booking, quotation or invoice. Stored as JSON. */
public record LineItem(String code, String description, BigDecimal quantity, BigDecimal unitPrice) {

    public BigDecimal amount() {
        return Money.round(quantity.multiply(unitPrice));
    }
}
