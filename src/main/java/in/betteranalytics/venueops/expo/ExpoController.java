package in.betteranalytics.venueops.expo;

import in.betteranalytics.venueops.payments.PaymentController;
import in.betteranalytics.venueops.payments.PaymentMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/expos")
@PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR','ACCOUNTS')")
public class ExpoController {
    private final ExpoService service;

    public ExpoController(ExpoService service) {
        this.service = service;
    }

    public record CreateRequest(@NotBlank String name, @NotNull UUID hallId, @NotNull LocalDate startDate,
                                @Min(1) @Max(15) int days, boolean venueRun, @Min(1) @Max(26) int rows,
                                @Min(1) @Max(40) int cols, @Positive int stallSizeSqft, @NotNull @Positive BigDecimal stallPrice) {}
    public record HoldRequest(@NotBlank String exhibitorName, @NotBlank String exhibitorPhone, String exhibitorGstin, @Min(1) @Max(30) int holdDays) {}
    public record ConfirmRequest(BigDecimal powerKw, String furniture) {}
    public record PayRequest(@NotNull @Positive BigDecimal amount, @NotNull PaymentMode mode, String reference) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public Expo create(@Valid @RequestBody CreateRequest r) {
        return service.create(r.name(), r.hallId(), r.startDate(), r.days(), r.venueRun(), r.rows(), r.cols(),
                r.stallSizeSqft(), r.stallPrice());
    }

    @GetMapping
    public List<Expo> list() {
        return service.list();
    }

    @GetMapping("/{id}/stalls")
    public List<Stall> stalls(@PathVariable UUID id) {
        return service.stalls(id);
    }

    @GetMapping("/{id}/summary")
    public ExpoService.Summary summary(@PathVariable UUID id) {
        return service.summary(id);
    }

    @PostMapping("/stalls/{stallId}/hold")
    public Stall hold(@PathVariable UUID stallId, @Valid @RequestBody HoldRequest r) {
        return service.hold(stallId, r.exhibitorName(), r.exhibitorPhone(), r.exhibitorGstin(), r.holdDays());
    }

    @PostMapping("/stalls/{stallId}/confirm")
    public Stall confirm(@PathVariable UUID stallId, @RequestBody(required = false) ConfirmRequest r) {
        return service.confirm(stallId, r == null ? null : r.powerKw(), r == null ? null : r.furniture());
    }

    @PostMapping("/stalls/{stallId}/release")
    public Stall release(@PathVariable UUID stallId) {
        return service.release(stallId);
    }

    @PostMapping("/stalls/{stallId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','ACCOUNTS')")
    public PaymentController.PaymentView pay(@PathVariable UUID stallId, @Valid @RequestBody PayRequest r) {
        return PaymentController.PaymentView.of(service.pay(stallId, r.amount(), r.mode(), r.reference()));
    }
}
