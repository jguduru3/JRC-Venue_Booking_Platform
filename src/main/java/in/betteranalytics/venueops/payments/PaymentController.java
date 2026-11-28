package in.betteranalytics.venueops.payments;

import in.betteranalytics.venueops.integration.PaymentGateway;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('OWNER','MANAGER','ACCOUNTS')")
public class PaymentController {
    private final PaymentService payments;
    private final InvoiceService invoices;

    public PaymentController(PaymentService payments, InvoiceService invoices) {
        this.payments = payments;
        this.invoices = invoices;
    }

    public record RecordRequest(@NotNull @Positive BigDecimal amount, @NotNull PaymentMode mode, String reference) {}
    public record PaymentView(UUID id, UUID bookingId, UUID stallId, BigDecimal amount, PaymentMode mode, String reference,
                              LocalDate paidOn, String receivedBy, String receiptNo) {
        public static PaymentView of(Payment p) {
            return new PaymentView(p.getId(), p.getBookingId(), p.getStallId(), p.getAmount(), p.getMode(), p.getReference(),
                    p.getPaidOn(), p.getReceivedBy(), p.getReceiptNo());
        }
    }

    @PostMapping("/bookings/{bookingId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentView record(@PathVariable UUID bookingId, @Valid @RequestBody RecordRequest r) {
        return PaymentView.of(payments.recordForBooking(bookingId, r.amount(), r.mode(), r.reference()));
    }

    @GetMapping("/bookings/{bookingId}/payments")
    public List<PaymentView> forBooking(@PathVariable UUID bookingId) {
        return payments.forBooking(bookingId).stream().map(PaymentView::of).toList();
    }

    @PostMapping("/bookings/{bookingId}/payment-link")
    public PaymentGateway.PaymentLink link(@PathVariable UUID bookingId) {
        return payments.paymentLink(bookingId);
    }

    @GetMapping("/payments")
    public List<PaymentView> list(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return payments.list(from, to).stream().map(PaymentView::of).toList();
    }

    @GetMapping("/payments/outstanding")
    public PaymentService.Outstanding outstanding() {
        return payments.outstanding();
    }

    @PostMapping("/bookings/{bookingId}/invoice")
    public InvoiceView issueInvoice(@PathVariable UUID bookingId) {
        return invoices.view(invoices.issueForBooking(bookingId));
    }

    @GetMapping("/invoices")
    public List<InvoiceView> invoices() {
        return invoices.list().stream().map(invoices::view).toList();
    }

    @GetMapping("/invoices/{id}")
    public InvoiceView invoice(@PathVariable UUID id) {
        return invoices.view(invoices.get(id));
    }
}
