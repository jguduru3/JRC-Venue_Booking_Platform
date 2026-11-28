package in.betteranalytics.venueops.tenancy;

import org.springframework.jdbc.datasource.DelegatingDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Stamps every pooled connection with the current tenant before use, so PostgreSQL
 * row-level security policies (V4 migration) can enforce isolation in the database.
 */
public class TenantAwareDataSource extends DelegatingDataSource {

    private static final String SQL =
            "select set_config('app.tenant_id', ?, false), set_config('app.bypass_rls', ?, false)";

    public TenantAwareDataSource(DataSource target) {
        super(target);
    }

    @Override
    public Connection getConnection() throws SQLException {
        return stamp(super.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return stamp(super.getConnection(username, password));
    }

    private Connection stamp(Connection c) throws SQLException {
        UUID tenant = TenantContext.current();
        boolean bypass = TenantContext.isPlatformBypass();
        try (PreparedStatement ps = c.prepareStatement(SQL)) {
            ps.setString(1, tenant == null ? "" : tenant.toString());
            ps.setString(2, bypass ? "on" : "off");
            ps.execute();
        } catch (SQLException e) {
            c.close();
            throw e;
        }
        return c;
    }
}
