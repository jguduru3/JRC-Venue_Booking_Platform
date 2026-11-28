package in.betteranalytics.venueops.tenancy;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Holds the tenant for the current request / job. Set by {@link TenantFilter} from the JWT,
 * or explicitly by webhooks, public endpoints and background jobs via {@link #runAs}.
 */
public final class TenantContext {

    /** Used when no tenant is set: matches no rows, so nothing leaks. */
    public static final UUID NONE = new UUID(0L, 0L);

    private static final ThreadLocal<UUID> TENANT = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> PLATFORM = ThreadLocal.withInitial(() -> false);

    private TenantContext() {}

    public static void set(UUID tenantId) { TENANT.set(tenantId); }

    public static UUID current() { return TENANT.get(); }

    public static UUID require() {
        UUID t = TENANT.get();
        if (t == null) throw new IllegalStateException("No tenant in context");
        return t;
    }

    public static boolean isPlatformBypass() { return PLATFORM.get(); }

    public static void clear() {
        TENANT.remove();
        PLATFORM.remove();
    }

    /** Run work as a tenant (new transactions inside will pick it up). Restores the previous context. */
    public static <T> T runAs(UUID tenantId, Supplier<T> work) {
        UUID prevTenant = TENANT.get();
        boolean prevPlatform = PLATFORM.get();
        TENANT.set(tenantId);
        PLATFORM.set(false);
        try {
            return work.get();
        } finally {
            restore(prevTenant, prevPlatform);
        }
    }

    public static void runAs(UUID tenantId, Runnable work) {
        runAs(tenantId, () -> { work.run(); return null; });
    }

    /**
     * Cross-tenant work for the Better Analytics platform console and scheduled jobs.
     * Sets app.bypass_rls=on for connections checked out inside. Use only with native/JDBC queries.
     */
    public static <T> T runAsPlatform(Supplier<T> work) {
        UUID prevTenant = TENANT.get();
        boolean prevPlatform = PLATFORM.get();
        TENANT.remove();
        PLATFORM.set(true);
        try {
            return work.get();
        } finally {
            restore(prevTenant, prevPlatform);
        }
    }

    private static void restore(UUID tenant, boolean platform) {
        if (tenant == null) TENANT.remove(); else TENANT.set(tenant);
        PLATFORM.set(platform);
    }
}
