package in.betteranalytics.venueops.halls;

import in.betteranalytics.venueops.bookings.AvailabilityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
@RequestMapping("/api/halls")
public class HallController {
    private final HallService service;
    private final AvailabilityService availability;

    public HallController(HallService service, AvailabilityService availability) {
        this.service = service;
        this.availability = availability;
    }

    public record HallRequest(@NotBlank String name, @Positive int capacity, @NotNull @PositiveOrZero BigDecimal baseRent, String sectionCodes) {}
    public record HallPatch(String name, @Positive Integer capacity, @PositiveOrZero BigDecimal baseRent, String sectionCodes) {}
    public record BlockRequest(@NotNull LocalDate date, @NotNull Slot slot, String reason) {}
    public record HallView(UUID id, String name, int capacity, BigDecimal baseRent, List<String> sections) {
        static HallView of(Hall h) { return new HallView(h.getId(), h.getName(), h.getCapacity(), h.getBaseRent(), h.sections()); }
    }
    public record BlockView(UUID id, UUID hallId, LocalDate date, Slot slot, String reason, String createdBy) {}

    @GetMapping
    public List<HallView> list() {
        return service.list().stream().map(HallView::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OWNER')")
    public HallView create(@Valid @RequestBody HallRequest r) {
        return HallView.of(service.create(r.name(), r.capacity(), r.baseRent(), r.sectionCodes()));
    }

    /** Rent and capacity changes are owner-only (they change every future quote). */
    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public HallView update(@PathVariable UUID id, @Valid @RequestBody HallPatch r) {
        return HallView.of(service.update(id, r.name(), r.capacity(), r.baseRent(), r.sectionCodes()));
    }

    @PostMapping("/{id}/blocks")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public BlockView block(@PathVariable UUID id, @Valid @RequestBody BlockRequest r) {
        DateBlock b = service.block(id, r.date(), r.slot(), r.reason());
        return new BlockView(b.getId(), b.getHallId(), b.getBlockDate(), b.getSlot(), b.getReason(), b.getCreatedBy());
    }

    @DeleteMapping("/blocks/{blockId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public void unblock(@PathVariable UUID blockId) {
        service.unblock(blockId);
    }

    @GetMapping("/availability")
    public List<AvailabilityService.HallDay> availability(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return availability.day(date);
    }
}
