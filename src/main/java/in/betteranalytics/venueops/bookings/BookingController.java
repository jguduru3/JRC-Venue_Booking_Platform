package in.betteranalytics.venueops.bookings;

import in.betteranalytics.venueops.common.LineItem;
import in.betteranalytics.venueops.halls.Slot;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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
@RequestMapping("/api/bookings")
public class BookingController {
    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    public record CreateRequest(UUID enquiryId, @NotBlank String customerName, @NotBlank String customerPhone,
                                String customerEmail, @NotBlank String eventType, @NotNull UUID hallId, String sectionCode,
                                @NotNull Slot slot, @NotNull LocalDate startDate, @Min(1) @Max(30) int days,
                                @Min(0) @Max(5) int setupDays, @Min(0) @Max(5) int teardownDays, @Positive int guests,
                                @NotNull PackageType packageType, List<LineItem> lineItems,
                                boolean corporate, String companyName, String gstin) {}
    public record CancelRequest(@NotBlank String reason) {}

    public record BookingView(UUID id, String reference, UUID enquiryId, String customerName, String customerPhone,
                              String customerEmail, String eventType, UUID hallId, String sectionCode, Slot slot,
                              LocalDate startDate, LocalDate endDate, int days, int setupDays, int teardownDays, int guests,
                              PackageType packageType, List<LineItem> lineItems, BigDecimal hallRent, BigDecimal servicesAmount,
                              BigDecimal discount, BigDecimal taxableAmount, BigDecimal gstAmount, BigDecimal total,
                              BookingStatus status, boolean corporate, String companyName, String gstin,
                              String cancellationReason, BigDecimal refundAmount) {
        public static BookingView of(Booking b) {
            return new BookingView(b.getId(), b.getReference(), b.getEnquiryId(), b.getCustomerName(), b.getCustomerPhone(),
                    b.getCustomerEmail(), b.getEventType(), b.getHallId(), b.getSectionCode(), b.getSlot(), b.getStartDate(),
                    b.endDate(), b.getDays(), b.getSetupDays(), b.getTeardownDays(), b.getGuests(), b.getPackageType(),
                    b.getLineItems(), b.getHallRent(), b.getServicesAmount(), b.getDiscount(), b.getTaxableAmount(),
                    b.getGstAmount(), b.getTotal(), b.getStatus(), b.isCorporate(), b.getCompanyName(), b.getGstin(),
                    b.getCancellationReason(), b.getRefundAmount());
        }
    }
    public record SheetView(BookingView booking, Dues.Summary dues) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR')")
    public BookingView confirm(@Valid @RequestBody CreateRequest r) {
        return BookingView.of(service.confirm(toNew(r)));
    }

    private static BookingService.NewBooking toNew(CreateRequest r) {
        return new BookingService.NewBooking(r.enquiryId(), r.customerName(), r.customerPhone(),
                r.customerEmail(), r.eventType(), r.hallId(), r.sectionCode(), r.slot(), r.startDate(), r.days(), r.setupDays(),
                r.teardownDays(), r.guests(), r.packageType(), r.lineItems(), r.corporate(), r.companyName(), r.gstin());
    }

    /** Server-side price, payment schedule and clashes for a prospective booking. Nothing is saved. */
    @PostMapping("/estimate")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR')")
    public BookingService.Estimate estimate(@Valid @RequestBody CreateRequest r) {
        return service.estimate(toNew(r));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR','ACCOUNTS','KITCHEN')")
    public List<BookingView> list(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.list(from, to).stream().map(BookingView::of).toList();
    }

    @GetMapping("/upcoming")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR','ACCOUNTS','KITCHEN')")
    public List<BookingView> upcoming() {
        return service.upcoming().stream().map(BookingView::of).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR','ACCOUNTS','KITCHEN')")
    public SheetView sheet(@PathVariable UUID id) {
        return new SheetView(BookingView.of(service.get(id)), service.dues(id));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public BookingView cancel(@PathVariable UUID id, @Valid @RequestBody CancelRequest r) {
        return BookingView.of(service.cancel(id, r.reason()));
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR')")
    public BookingView complete(@PathVariable UUID id) {
        return BookingView.of(service.complete(id));
    }
}
