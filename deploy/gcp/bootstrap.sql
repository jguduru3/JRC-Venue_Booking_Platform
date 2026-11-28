-- Run ONCE per environment, connected to the venueops database as the owner user created by Terraform
-- (e.g. Cloud SQL Studio, or `cloud-sql-proxy` + psql). Replace the password with the value stored in
-- Secret Manager secret "venueops-db-app-password".
--
-- Why not create app_user in Terraform? Users created through the Cloud SQL API join cloudsqlsuperuser,
-- which can bypass row-level security. A role created here with SQL does not.
CREATE ROLE app_user LOGIN PASSWORD 'REPLACE_WITH_SECRET' NOSUPERUSER NOBYPASSRLS NOCREATEDB NOCREATEROLE;
GRANT CONNECT ON DATABASE venueops TO app_user;
-- Flyway (migration V4) grants table privileges to app_user on first deploy.
-- Verify: should return false.
SELECT coalesce(bool_or(r.rolsuper OR r.rolbypassrls), false) AS can_bypass
FROM pg_roles r WHERE pg_has_role('app_user', r.oid, 'member');
