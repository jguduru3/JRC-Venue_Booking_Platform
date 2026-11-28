package in.betteranalytics.venueops.payments;

import in.betteranalytics.venueops.common.LineItem;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A GST tax invoice as clients see it: seller and buyer details, lines, tax split and (for bookings) what is paid.
 * Internal fields (tenant id, version, timestamps) are deliberately absent.
 */
public record InvoiceView(UUID id, String number, LocalDate issuedOn, UUID bookingId, String bookingReference, UUID stallId,
                          Party seller, String buyerName, String buyerGstin, String buyerStateCode, List<LineItem> lineItems,
                          BigDecimal taxable, BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal total,
                          BigDecimal paid, BigDecimal balance) {

    public record Party(String name, String legalName, String gstin, String stateCode, String address, String phone) {}
}
