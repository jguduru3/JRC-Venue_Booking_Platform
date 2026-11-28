package in.betteranalytics.venueops.tenancy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Refuses to run if the runtime database role could bypass row-level security
 * (superuser, BYPASSRLS, or membership of such a role — e.g. Cloud SQL's cloudsqlsuperuser).
 * Tenant isolation would silently degrade to "application filter only" otherwise.
 */
@Component
public class DatabaseRoleGuard {
    private static final Logger log = LoggerFactory.getLogger(DatabaseRoleGuard.class);

    private final JdbcTemplate jdbc;
    private final boolean enforce;

    public DatabaseRoleGuard(JdbcTemplate jdbc, @Value("${app.security.enforce-rls-role:true}") boolean enforce) {
        this.jdbc = jdbc;
        this.enforce = enforce;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void check() {
        Boolean unsafe = jdbc.queryForObject("""
                select coalesce(bool_or(r.rolsuper or r.rolbypassrls), false)
                from pg_roles r
                where pg_has_role(current_user, r.oid, 'member')
                """, Boolean.class);
        if (Boolean.TRUE.equals(unsafe)) {
            String msg = "Database role '" + jdbc.queryForObject("select current_user", String.class)
                    + "' can bypass row-level security. Connect as a restricted role (see deploy/gcp/bootstrap.sql).";
            if (enforce) throw new IllegalStateException(msg);
            log.warn(msg);
        } else {
            log.info("Database role check passed: row-level security is enforced for the runtime role.");
        }
    }
}
