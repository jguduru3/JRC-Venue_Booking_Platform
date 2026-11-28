-- Per-venue commercial rules (cancellation tiers, payment schedule, rent factors).
-- No row = the product defaults. Each booking keeps a snapshot of the rules it was sold under.
CREATE TABLE venue_policies (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL UNIQUE REFERENCES tenants(id),
    rules       jsonb NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    version     bigint NOT NULL DEFAULT 0
);

ALTER TABLE venue_policies ENABLE ROW LEVEL SECURITY;
ALTER TABLE venue_policies FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON venue_policies
  USING (
    current_setting('app.bypass_rls', true) = 'on'
    OR tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid
  )
  WITH CHECK (
    current_setting('app.bypass_rls', true) = 'on'
    OR tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid
  );

-- Terms agreed at confirmation. NULL for bookings made before this migration (they fall back to the venue's rules).
ALTER TABLE bookings ADD COLUMN policy jsonb;
