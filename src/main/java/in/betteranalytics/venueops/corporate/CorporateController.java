package in.betteranalytics.venueops.corporate;

import in.betteranalytics.venueops.common.LineItem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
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
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/corporate")
public class CorporateController {
    private final CorporateService service;

    public CorporateController(CorporateService service) {
        this.service = service;
    }

    public record QuoteRequest(@NotNull UUID enquiryId, @NotEmpty List<LineItem> lineItems) {}
    public record StatusRequest(@NotNull QuotationStatus status) {}
    public record DepositRequest(@NotNull UUID bookingId, @NotNull @Positive BigDecimal amount) {}
    public record SettleRequest(@NotNull @PositiveOrZero BigDecimal deductions, String notes) {}
    public record UtilityRequest(@NotNull UUID bookingId, @NotNull @PositiveOrZero BigDecimal openingKwh,
                                 @NotNull @PositiveOrZero BigDecimal closingKwh, @NotNull @Positive BigDecimal ratePerKwh) {}

    @PostMapping("/quotations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR')")
    public Quotation quote(@Valid @RequestBody QuoteRequest r) {
        return service.createQuote(r.enquiryId(), r.lineItems());
    }

    @GetMapping("/quotations")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR','ACCOUNTS')")
    public List<Quotation> quotes(@RequestParam(required = false) UUID enquiryId) {
        return service.quotes(enquiryId);
    }

    @PostMapping("/quotations/{id}/status")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR')")
    public Quotation status(@PathVariable UUID id, @Valid @RequestBody StatusRequest r) {
        return service.setQuoteStatus(id, r.status());
    }

    @PostMapping("/deposits")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','ACCOUNTS')")
    public SecurityDeposit hold(@Valid @RequestBody DepositRequest r) {
        return service.holdDeposit(r.bookingId(), r.amount());
    }

    @PostMapping("/deposits/{id}/settle")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','ACCOUNTS')")
    public SecurityDeposit settle(@PathVariable UUID id, @Valid @RequestBody SettleRequest r) {
        return service.settleDeposit(id, r.deductions(), r.notes());
    }

    @GetMapping("/deposits")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','ACCOUNTS')")
    public List<SecurityDeposit> held() {
        return service.heldDeposits();
    }

    @PostMapping("/utilities")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','ACCOUNTS')")
    public UtilityReading utility(@Valid @RequestBody UtilityRequest r) {
        return service.recordUtility(r.bookingId(), r.openingKwh(), r.closingKwh(), r.ratePerKwh());
    }

    @GetMapping("/utilities")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','ACCOUNTS')")
    public List<UtilityReading> utilities(@RequestParam UUID bookingId) {
        return service.utilities(bookingId);
    }
}
