package in.betteranalytics.venueops.integration;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** Stand-in: returns a fake link. Real adapter must verify webhook signatures (see WebhookController). */
@Component
public class FakePaymentGateway implements PaymentGateway {
    @Override
    public PaymentLink createLink(String reference, BigDecimal amount, String customerPhone, String description) {
        String id = "plink_" + UUID.randomUUID().toString().substring(0, 12);
        return new PaymentLink(id, "https://pay.example.local/" + id + "?amount=" + amount);
    }
}
