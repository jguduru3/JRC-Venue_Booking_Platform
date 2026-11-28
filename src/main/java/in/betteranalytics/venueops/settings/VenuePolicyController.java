package in.betteranalytics.venueops.settings;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Venue commercial rules. Sales and accounts staff read them (quotes, refunds); only the owner changes them. */
@RestController
@RequestMapping("/api/settings/policy")
public class VenuePolicyController {
    private final VenuePolicyService service;

    public VenuePolicyController(VenuePolicyService service) {
        this.service = service;
    }

    public record PolicyRequest(@NotEmpty List<VenuePolicy.RefundTier> cancellationTiers,
                                @NotNull Integer advancePct, @NotNull Integer secondPct,
                                @NotNull Integer secondDueDaysBefore, @NotNull Integer balanceDueDaysBefore,
                                @NotNull Integer halfDayRentPct, @NotNull Integer sectionRentPct,
                                @NotNull Integer setupDayRentPct, @NotNull Integer inHouseDiscountPct) {
        VenuePolicy toPolicy() {
            return new VenuePolicy(cancellationTiers, advancePct, secondPct, secondDueDaysBefore, balanceDueDaysBefore,
                    halfDayRentPct, sectionRentPct, setupDayRentPct, inHouseDiscountPct);
        }
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','COORDINATOR','ACCOUNTS')")
    public VenuePolicy get() {
        return service.current();
    }

    @PutMapping
    @PreAuthorize("hasRole('OWNER')")
    public VenuePolicy update(@Valid @RequestBody PolicyRequest r) {
        return service.update(r.toPolicy());
    }
}
