package in.betteranalytics.venueops.jobs;

import in.betteranalytics.venueops.bookings.Booking;
import in.betteranalytics.venueops.corporate.CorporateService;
import in.betteranalytics.venueops.enquiries.EnquiryService;
import in.betteranalytics.venueops.expo.ExpoService;
import in.betteranalytics.venueops.integration.Notification;
import in.betteranalytics.venueops.integration.NotificationGateway;
import in.betteranalytics.venueops.payments.PaymentService;
import in.betteranalytics.venueops.bookings.BookingRepository;
import in.betteranalytics.venueops.tenancy.Tenant;
import in.betteranalytics.venueops.tenancy.TenantContext;
import in.betteranalytics.venueops.tenancy.TenantRepository;
import in.betteranalytics.venueops.tenancy.TenantStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Daily housekeeping, triggered by Cloud Scheduler (OIDC-authenticated Cloud Run call + X-Jobs-Token).
 * Runs per tenant so every query stays inside that tenant's data.
 */
@RestController
@RequestMapping("/internal/jobs")
public class JobsController {
    private static final Logger log = LoggerFactory.getLogger(JobsController.class);

    private final TenantRepository tenants;
    private final PaymentService payments;
    private final BookingRepository bookings;
    private final EnquiryService enquiries;
    private final CorporateService corporate;
    private final ExpoService expos;
    private final NotificationGateway notify;
    private final String token;

    public JobsController(TenantRepository tenants, PaymentService payments, BookingRepository bookings,
                          EnquiryService enquiries, CorporateService corporate, ExpoService expos,
                          NotificationGateway notify, @Value("${app.jobs.token}") String token) {
        this.tenants = tenants;
        this.payments = payments;
        this.bookings = bookings;
        this.enquiries = enquiries;
        this.corporate = corporate;
        this.expos = expos;
        this.notify = notify;
        this.token = token;
    }

    @PostMapping("/daily")
    public ResponseEntity<Map<String, Object>> daily(@RequestHeader(value = "X-Jobs-Token", required = false) String provided) {
        if (provided == null || !MessageDigest.isEqual(provided.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (Tenant t : tenants.findAll()) {
            if (t.getStatus() != TenantStatus.ACTIVE) continue;
            try {
                Map<String, Integer> r = TenantContext.runAs(t.getId(), () -> runFor(t));
                result.put(t.getSlug(), r);
            } catch (RuntimeException e) {
                log.error("Daily job failed for tenant {}", t.getSlug(), e);
                result.put(t.getSlug(), "FAILED: " + e.getMessage());
            }
        }
        return ResponseEntity.ok(result);
    }

    private Map<String, Integer> runFor(Tenant t) {
        int reminders = 0;
        for (PaymentService.DueRow row : payments.outstanding().rows()) {
            if (!row.overdue()) continue;
            Booking b = bookings.findById(row.bookingId()).orElseThrow();
            notify.send(new Notification(Notification.Channel.WHATSAPP, b.getCustomerPhone(), "instalment_overdue",
                    Map.of("name", b.getCustomerName(), "amount", row.nextDue().outstanding().toPlainString(), "venue", t.getName())));
            reminders++;
        }
        int followUps = enquiries.overdueFollowUps().size();
        int expiredQuotes = corporate.expireOldQuotes();
        int releasedStalls = expos.releaseExpiredHolds();
        return Map.of("paymentReminders", reminders, "overdueFollowUps", followUps,
                "expiredQuotes", expiredQuotes, "releasedStallHolds", releasedStalls);
    }
}
