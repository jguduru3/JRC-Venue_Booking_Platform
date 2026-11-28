-- Local dev setup for VenueOps on the native PostgreSQL 16 service (port 5433).
-- Mirrors docker-compose.yml + deploy/local/init-roles.sql. Run as the postgres superuser.
CREATE ROLE venueops LOGIN PASSWORD 'venueops' NOSUPERUSER CREATEDB;
CREATE DATABASE venueops OWNER venueops;
CREATE ROLE app_user LOGIN PASSWORD 'app_password' NOSUPERUSER NOBYPASSRLS;
GRANT CONNECT ON DATABASE venueops TO app_user;
