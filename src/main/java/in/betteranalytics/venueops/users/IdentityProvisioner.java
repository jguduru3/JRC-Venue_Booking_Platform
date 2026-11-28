package in.betteranalytics.venueops.users;

import java.util.UUID;

/**
 * Creates/updates the login account and sets custom claims {tenant_id, roles}.
 * Production implementation: Firebase Admin SDK against Google Identity Platform
 * (auth.createUser + auth.setCustomUserClaims + generatePasswordResetLink / email link).
 */
public interface IdentityProvisioner {
    /** @return external uid of the identity account */
    String provision(UUID tenantId, String email, String name, String role);

    void updateRole(String externalUid, UUID tenantId, String role);

    void disable(String externalUid);
}
