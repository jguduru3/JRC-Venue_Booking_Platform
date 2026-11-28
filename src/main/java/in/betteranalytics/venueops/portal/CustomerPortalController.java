package in.betteranalytics.venueops.portal;

import in.betteranalytics.venueops.bookings.BookingController;
import in.betteranalytics.venueops.bookings.BookingService;
import in.betteranalytics.venueops.integration.PaymentGateway;
import in.betteranalytics.venueops.maintenance.Issue;
import in.betteranalytics.venueops.maintenance.IssueService;
import in.betteranalytics.venueops.payments.PaymentController;
import in.betteranalytics.venueops.payments.PaymentService;
import in.betteranalytics.venueops.security.CurrentUser;
import in.betteranalytics.venueops.vendors.Vendor;
import in.betteranalytics.venueops.vendors.VendorService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * The customer's own app. Tokens carry role CUSTOMER and a booking_id claim
 * (issued after phone OTP sign-in via Identity Platform). Customers only ever see their booking.
 */
@RestController
@RequestMapping("/api/portal")
public class CustomerPortalController {
    private final BookingService bookings;
    private final PaymentService payments;
    private final IssueService issues;
    private final VendorService vendors;

    public CustomerPortalController(BookingService bookings, PaymentService payments, IssueService issues, VendorService vendors) {
        this.bookings = bookings;
        this.payments = payments;
        this.issues = issues;
        this.vendors = vendors;
    }

    public record IssueRequest(@NotBlank String description, String location, boolean withPhoto) {}

    private UUID myBooking() {
        return CurrentUser.bookingId().orElseThrow(() -> new AccessDeniedException("No booking on this login"));
    }

    @GetMapping("/booking")
    public BookingController.SheetView booking() {
        UUID id = myBooking();
        return new BookingController.SheetView(BookingController.BookingView.of(bookings.get(id)), bookings.dues(id));
    }

    @GetMapping("/payments")
    public List<PaymentController.PaymentView> payments() {
        return payments.forBooking(myBooking()).stream().map(PaymentController.PaymentView::of).toList();
    }

    @PostMapping("/payment-link")
    public PaymentGateway.PaymentLink payNow() {
        return payments.paymentLink(myBooking());
    }

    @GetMapping("/vendors")
    public List<Vendor> vendors() {
        return vendors.list(true);
    }

    @PostMapping("/issues")
    @ResponseStatus(HttpStatus.CREATED)
    public IssueService.Reported report(@Valid @RequestBody IssueRequest r) {
        return issues.report("Guest report", r.description(), r.location(), Issue.Priority.MED, Issue.Source.GUEST,
                myBooking(), r.withPhoto(), null);
    }
}
