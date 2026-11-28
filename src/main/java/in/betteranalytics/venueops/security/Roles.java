package in.betteranalytics.venueops.security;

/**
 * Roles carried in the JWT "roles" claim (Identity Platform custom claim).
 * OWNER = venue super admin. Profit figures and plan/billing are OWNER-only.
 */
public final class Roles {
    public static final String PLATFORM_ADMIN = "PLATFORM_ADMIN";
    public static final String OWNER = "OWNER";
    public static final String MANAGER = "MANAGER";
    public static final String COORDINATOR = "COORDINATOR";
    public static final String ACCOUNTS = "ACCOUNTS";
    public static final String MAINTENANCE = "MAINTENANCE";
    public static final String VALET = "VALET";
    public static final String KITCHEN = "KITCHEN";
    public static final String CUSTOMER = "CUSTOMER";

    /** SpEL helpers for @PreAuthorize. */
    public static final String ADMINS = "hasAnyRole('OWNER','MANAGER')";
    public static final String SALES = "hasAnyRole('OWNER','MANAGER','COORDINATOR')";
    public static final String FINANCE = "hasAnyRole('OWNER','MANAGER','ACCOUNTS')";
    public static final String STAFF = "hasAnyRole('OWNER','MANAGER','COORDINATOR','ACCOUNTS','MAINTENANCE','VALET','KITCHEN')";
    public static final String OPS = "hasAnyRole('OWNER','MANAGER','COORDINATOR','MAINTENANCE')";
    public static final String VALET_DESK = "hasAnyRole('OWNER','MANAGER','VALET')";
    public static final String KITCHEN_DESK = "hasAnyRole('OWNER','MANAGER','COORDINATOR','KITCHEN')";

    private Roles() {}

    public static boolean isKnown(String role) {
        return switch (role) {
            case OWNER, MANAGER, COORDINATOR, ACCOUNTS, MAINTENANCE, VALET, KITCHEN, CUSTOMER -> true;
            default -> false;
        };
    }
}
