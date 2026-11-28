package in.betteranalytics.venueops.security;

import in.betteranalytics.venueops.common.NotFoundException;
import in.betteranalytics.venueops.tenancy.Tenant;
import in.betteranalytics.venueops.tenancy.TenantRepository;
import jakarta.validation.constraints.NotBlank;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * LOCAL/TEST ONLY. Issues a token for any tenant + role so you can drive the API from Swagger or curl.
 * In production, tokens come from Google Identity Platform sign-in.
 */
@RestController
@RequestMapping("/api/dev")
@Profile({"local", "test"})
public class DevTokenController {

    public record TokenRequest(String tenantSlug, @NotBlank String role, String name, String email, String bookingId) {}

    private final JwtEncoder encoder;
    private final TenantRepository tenants;

    public DevTokenController(JwtEncoder encoder, TenantRepository tenants) {
        this.encoder = encoder;
        this.tenants = tenants;
    }

    @PostMapping("/token")
    public Map<String, String> token(@RequestBody TokenRequest r) {
        return Map.of("token", issue(r));
    }

    public String issue(TokenRequest r) {
        Instant now = Instant.now();
        String email = r.email() != null ? r.email() : r.role().toLowerCase() + "@example.com";
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("venueops-local")
                .subject(email)
                .issuedAt(now)
                .expiresAt(now.plus(12, ChronoUnit.HOURS))
                .claim("email", email)
                .claim("name", r.name() != null ? r.name() : r.role())
                .claim("roles", List.of(r.role()));
        if (r.tenantSlug() != null && !r.tenantSlug().isBlank()) {
            Tenant t = tenants.findBySlug(r.tenantSlug()).orElseThrow(() -> new NotFoundException("Tenant", r.tenantSlug()));
            claims.claim("tenant_id", t.getId().toString());
        }
        if (r.bookingId() != null) claims.claim("booking_id", r.bookingId());
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }
}
