package in.betteranalytics.venueops.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;
import java.util.UUID;

public final class CurrentUser {
    private CurrentUser() {}

    public static String name() {
        return jwt().map(j -> {
            String n = j.getClaimAsString("name");
            if (n != null) return n;
            String e = j.getClaimAsString("email");
            return e != null ? e : j.getSubject();
        }).orElse("system");
    }

    /** Stable identity of the caller (JWT subject), or empty outside a request. */
    public static Optional<String> subject() {
        return jwt().map(Jwt::getSubject);
    }

    public static boolean hasRole(String role) {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.getAuthorities().stream().anyMatch(g -> g.getAuthority().equals("ROLE_" + role));
    }

    /** Customer-portal tokens carry the booking they may see. */
    public static Optional<UUID> bookingId() {
        return jwt().map(j -> j.getClaimAsString("booking_id")).filter(s -> !s.isBlank()).map(UUID::fromString);
    }

    private static Optional<Jwt> jwt() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a instanceof JwtAuthenticationToken t) return Optional.of(t.getToken());
        return Optional.empty();
    }
}
