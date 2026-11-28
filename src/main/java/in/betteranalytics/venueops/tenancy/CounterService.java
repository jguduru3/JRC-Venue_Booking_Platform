package in.betteranalytics.venueops.tenancy;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Atomic, gap-free per-tenant sequences (invoice numbers, receipts, valet tokens, booking refs). */
@Service
public class CounterService {
    private final JdbcTemplate jdbc;

    public CounterService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public long next(String name) {
        Long v = jdbc.queryForObject("""
                insert into tenant_counters (id, tenant_id, name, value)
                values (gen_random_uuid(), ?, ?, 1)
                on conflict (tenant_id, name)
                do update set value = tenant_counters.value + 1, updated_at = now()
                returning value
                """, Long.class, TenantContext.require(), name);
        return v == null ? 1 : v;
    }
}
