package in.betteranalytics.venueops.tenancy;

import in.betteranalytics.venueops.security.Roles;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/**
 * Resolves the tenant for authenticated API calls from the JWT "tenant_id" claim.
 * Platform admins may act inside a tenant with the X-Tenant-ID header (audited by callers).
 * Suspended or expired tenants get 402/403 before any business code runs.
 */
public class TenantFilter extends OncePerRequestFilter {

    public static final String IMPERSONATE_HEADER = "X-Tenant-ID";

    private final TenantRepository tenants;
    private final Clock clock;

    public TenantFilter(TenantRepository tenants, Clock clock) {
        this.tenants = tenants;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String p = request.getRequestURI();
        return !p.startsWith("/api/") || p.startsWith("/api/public/") || p.startsWith("/api/webhooks/") || p.startsWith("/api/dev/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken jwtAuth)) {
            chain.doFilter(req, res);
            return;
        }
        Jwt jwt = jwtAuth.getToken();
        boolean platformAdmin = jwtAuth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + Roles.PLATFORM_ADMIN));

        String tenantClaim = jwt.getClaimAsString("tenant_id");
        String impersonate = req.getHeader(IMPERSONATE_HEADER);
        String chosen = platformAdmin && impersonate != null && !impersonate.isBlank() ? impersonate : tenantClaim;

        if (chosen == null || chosen.isBlank()) {
            if (platformAdmin) { // platform console: no tenant
                try {
                    chain.doFilter(req, res);
                } finally {
                    TenantContext.clear();
                }
                return;
            }
            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Token has no tenant");
            return;
        }

        UUID tenantId;
        try {
            tenantId = UUID.fromString(chosen);
        } catch (IllegalArgumentException e) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid tenant");
            return;
        }
        Optional<Tenant> tenant = tenants.findById(tenantId);
        if (tenant.isEmpty()) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Unknown tenant");
            return;
        }
        if (!tenant.get().isUsable(clock.instant()) && !platformAdmin) {
            res.sendError(HttpServletResponse.SC_PAYMENT_REQUIRED, "Subscription inactive");
            return;
        }
        TenantContext.set(tenantId);
        try {
            chain.doFilter(req, res);
        } finally {
            TenantContext.clear();
        }
    }
}
