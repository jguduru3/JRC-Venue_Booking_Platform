-- Runs once as the container superuser before Flyway. The app connects as this NON-superuser role,
-- exactly like production, so row-level security is really exercised by the tests.
CREATE ROLE app_user LOGIN PASSWORD 'app_password' NOSUPERUSER NOBYPASSRLS;
