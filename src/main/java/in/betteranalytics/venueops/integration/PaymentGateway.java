package in.betteranalytics.venueops.integration;

import java.math.BigDecimal;

/** Port for UPI/card collection (e.g. Razorpay/Cashfree payment links). */
public interface PaymentGateway {
    record PaymentLink(String id, String url) {}

    PaymentLink createLink(String reference, BigDecimal amount, String customerPhone, String description);
}
