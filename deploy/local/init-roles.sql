-- Runtime role: no superuser, no BYPASSRLS. Row-level security applies to it.
CREATE ROLE app_user LOGIN PASSWORD 'app_password' NOSUPERUSER NOBYPASSRLS;
GRANT CONNECT ON DATABASE venueops TO app_user;
