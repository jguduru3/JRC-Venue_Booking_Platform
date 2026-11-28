-- Database-enforced tenant isolation.
-- The application connects as a NON-owner, NON-superuser role (${appuser}) and sets
--   app.tenant_id   -> current tenant UUID   (every connection checkout)
--   app.bypass_rls  -> 'on' only for platform-admin code paths
-- FORCE makes the policies apply even to the table owner.
DO $$
DECLARE t text;
BEGIN
  FOREACH t IN ARRAY ARRAY[
    'tenant_counters','app_users','audit_events',
    'halls','date_blocks','enquiries','enquiry_logs','bookings','instalments','payments','invoices',
    'quotations','security_deposits','utility_readings',
    'vendors','vendor_tasks','issues','expos','stalls','delegates','dishes','menus','menu_items','valet_tickets'
  ] LOOP
    EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
    EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
    EXECUTE format($p$
      CREATE POLICY tenant_isolation ON %I
        USING (
          current_setting('app.bypass_rls', true) = 'on'
          OR tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid
        )
        WITH CHECK (
          current_setting('app.bypass_rls', true) = 'on'
          OR tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid
        )$p$, t);
  END LOOP;
END $$;

-- Grants for the runtime role (created outside Flyway: docker init script / Terraform).
DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${appuser}') THEN
    EXECUTE 'GRANT USAGE ON SCHEMA public TO "${appuser}"';
    EXECUTE 'GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO "${appuser}"';
    EXECUTE 'REVOKE ALL ON flyway_schema_history FROM "${appuser}"';
    EXECUTE 'ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO "${appuser}"';
  END IF;
END $$;
