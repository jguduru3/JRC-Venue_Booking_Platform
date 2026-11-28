package in.betteranalytics.venueops.tenancy;

/** Subscription plans and their limits. Prices live in the billing system, not here. */
public enum TenantPlan {
    TRIAL(3, 5, false),
    STARTER(3, 10, false),
    PROFESSIONAL(8, 40, true),
    ENTERPRISE(Integer.MAX_VALUE, Integer.MAX_VALUE, true);

    public final int maxHalls;
    public final int maxUsers;
    /** Expo stalls, delegate registration and corporate quotations. */
    public final boolean conventionModules;

    TenantPlan(int maxHalls, int maxUsers, boolean conventionModules) {
        this.maxHalls = maxHalls;
        this.maxUsers = maxUsers;
        this.conventionModules = conventionModules;
    }
}
