package in.betteranalytics.venueops.enquiries;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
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

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/enquiries")
@PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR')")
public class EnquiryController {
    private final EnquiryService service;

    public EnquiryController(EnquiryService service) {
        this.service = service;
    }

    public record CreateRequest(@NotBlank String customerName,
                                @NotBlank @Pattern(regexp = "^[0-9+ ]{10,15}$") String phone,
                                String email, @NotBlank String eventType, LocalDate eventDate,
                                @Positive Integer guests, @NotNull EnquirySource source, String owner, UUID hallId,
                                boolean corporate, String companyName, String gstin, String notes) {}
    public record NoteRequest(String note) {}
    public record LostRequest(@NotBlank String reason) {}
    public record FollowUpRequest(@NotNull LocalDate date) {}

    public record EnquiryView(UUID id, String customerName, String phone, String email, String eventType, LocalDate eventDate,
                              Integer guests, EnquirySource source, EnquiryStage stage, String owner, LocalDate followUpOn,
                              UUID hallId, boolean corporate, String companyName, String gstin, String notes,
                              String lostReason, UUID bookingId, Instant createdAt) {
        public static EnquiryView of(Enquiry e) {
            return new EnquiryView(e.getId(), e.getCustomerName(), e.getPhone(), e.getEmail(), e.getEventType(), e.getEventDate(),
                    e.getGuests(), e.getSource(), e.getStage(), e.getOwner(), e.getFollowUpOn(), e.getHallId(), e.isCorporate(),
                    e.getCompanyName(), e.getGstin(), e.getNotes(), e.getLostReason(), e.getBookingId(), e.getCreatedAt());
        }
    }
    public record LogView(Instant at, String note, String by) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EnquiryView create(@Valid @RequestBody CreateRequest r) {
        return EnquiryView.of(service.create(new EnquiryService.NewEnquiry(r.customerName(), r.phone(), r.email(), r.eventType(),
                r.eventDate(), r.guests(), r.source(), r.owner(), r.hallId(), r.corporate(), r.companyName(), r.gstin(), r.notes())));
    }

    @GetMapping
    public List<EnquiryView> list(@RequestParam(required = false) EnquiryStage stage) {
        return service.list(stage).stream().map(EnquiryView::of).toList();
    }

    @GetMapping("/{id}")
    public EnquiryView get(@PathVariable UUID id) {
        return EnquiryView.of(service.get(id));
    }

    @GetMapping("/{id}/history")
    public List<LogView> history(@PathVariable UUID id) {
        return service.history(id).stream().map(l -> new LogView(l.getCreatedAt(), l.getNote(), l.getByUser())).toList();
    }

    @PostMapping("/{id}/advance")
    public EnquiryView advance(@PathVariable UUID id) {
        return EnquiryView.of(service.advance(id));
    }

    @PostMapping("/{id}/calls")
    public EnquiryView logCall(@PathVariable UUID id, @RequestBody(required = false) NoteRequest r) {
        return EnquiryView.of(service.logCall(id, r == null ? null : r.note()));
    }

    @PostMapping("/{id}/follow-up")
    public EnquiryView followUp(@PathVariable UUID id, @Valid @RequestBody FollowUpRequest r) {
        return EnquiryView.of(service.scheduleFollowUp(id, r.date()));
    }

    @PostMapping("/{id}/lost")
    public EnquiryView lost(@PathVariable UUID id, @Valid @RequestBody LostRequest r) {
        return EnquiryView.of(service.markLost(id, r.reason()));
    }

    @GetMapping("/follow-ups")
    public Map<String, List<EnquiryView>> followUps() {
        return Map.of(
                "overdue", service.overdueFollowUps().stream().map(EnquiryView::of).toList(),
                "today", service.dueToday().stream().map(EnquiryView::of).toList());
    }

    @GetMapping("/pipeline")
    public Map<EnquiryStage, Long> pipeline() {
        return service.pipeline();
    }
}
