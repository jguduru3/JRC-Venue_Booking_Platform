package in.betteranalytics.venueops.publicapi;

import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.tenancy.Tenant;
import in.betteranalytics.venueops.tenancy.TenantContext;
import in.betteranalytics.venueops.tenancy.TenantPlan;
import in.betteranalytics.venueops.tenancy.TenantRepository;
import in.betteranalytics.venueops.valet.ValetService;
import in.betteranalytics.venueops.valet.ValetTicket;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Unauthenticated endpoints. Put Cloud Armor rate limiting in front of /api/public/** in production. */
@RestController
@RequestMapping("/api/public")
public class PublicController {
    private final OnboardingService onboarding;
    private final TenantRepository tenants;
    private final ValetService valet;

    public PublicController(OnboardingService onboarding, TenantRepository tenants, ValetService valet) {
        this.onboarding = onboarding;
        this.tenants = tenants;
        this.valet = valet;
    }

    public record SignupRequest(@NotBlank String venueName, @NotBlank String slug, @NotBlank String ownerName,
                                @Email @NotBlank String ownerEmail, String phone, String stateCode, String gstin) {}
    public record SignupResponse(UUID tenantId, String slug, TenantPlan plan) {}
    public record PlanView(TenantPlan plan, int maxHalls, int maxUsers, boolean conventionModules) {}
    public record GuestTicket(String token, String car, String status, String driver, String gate) {
        static GuestTicket of(ValetTicket t) {
            return new GuestTicket(t.getToken(), t.getCarDescription(), t.getStatus().name(), t.getDriverName(), t.getGate());
        }
    }
    public record GuestRequest(String gate) {}

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public SignupResponse signup(@Valid @RequestBody SignupRequest r) {
        Tenant t = onboarding.signup(new OnboardingService.Signup(r.venueName(), r.slug(), r.ownerName(), r.ownerEmail(),
                r.phone(), r.stateCode(), r.gstin(), TenantPlan.TRIAL));
        return new SignupResponse(t.getId(), t.getSlug(), t.getPlan());
    }

    @GetMapping("/plans")
    public List<PlanView> plans() {
        return Arrays.stream(TenantPlan.values()).map(p -> new PlanView(p, p.maxHalls, p.maxUsers, p.conventionModules)).toList();
    }

    /** Guest scans the QR on their valet card. */
    @GetMapping("/{slug}/valet/{token}")
    public GuestTicket valetStatus(@PathVariable String slug, @PathVariable String token) {
        return TenantContext.runAs(tenant(slug), () -> GuestTicket.of(valet.byToken(token)));
    }

    @PostMapping("/{slug}/valet/{token}/request")
    public GuestTicket requestCar(@PathVariable String slug, @PathVariable String token, @RequestBody(required = false) GuestRequest r) {
        return TenantContext.runAs(tenant(slug), () -> GuestTicket.of(valet.request(token, r == null ? null : r.gate())));
    }

    private UUID tenant(String slug) {
        return tenants.findBySlug(slug).filter(t -> t.getStatus() == in.betteranalytics.venueops.tenancy.TenantStatus.ACTIVE)
                .map(Tenant::getId).orElseThrow(() -> new NotFoundException("Venue", slug));
    }
}
