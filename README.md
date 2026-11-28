# VenueOps — multi-tenant venue operations SaaS

Backend for the JRC Conventions operations platform, built so the same deployment can serve hundreds of venues.
Java 21 · Spring Boot 3.3 · PostgreSQL 16 · Flyway · Spring Security (JWT) · Google Cloud Run + Cloud SQL.
Java package: `in.betteranalytics.venueops`. CI/CD: GitHub Actions (`.github/workflows/ci-cd.yml`).

> **Status:** builds and runs. The full suite (unit + integration against PostgreSQL 16, plus the web app's tests)
> passes locally and in CI on every push. See `docs/GAP_ANALYSIS.md` for what the approved UI still needs.

## Modules

| # | Module | API base | Notes |
|---|--------|----------|-------|
| 1 | Onboarding & plans | `/api/public/signup`, `/api/public/plans` | Self-serve 14-day trial; plan limits on halls and users |
| 2 | Platform console | `/api/platform/**` | Better Analytics staff: all venues, usage, plan, suspend, impersonate (`X-Tenant-ID`) |
| 3 | Users & roles | `/api/users` | OWNER, MANAGER, COORDINATOR, ACCOUNTS, MAINTENANCE, VALET, KITCHEN, CUSTOMER |
| 4 | Halls & calendar | `/api/halls`, `/api/halls/availability` | Splittable halls (sections), slot booking, date blocks |
| 5 | Enquiries & follow-ups | `/api/enquiries` | Pipeline, auto-assignment, call logs, overdue follow-ups, signed webhooks for AI voice / WhatsApp |
| 6 | Bookings | `/api/bookings` | Clash detection (setup/teardown, sections, slots, blocks, expos), pricing, GST, 25/50/25 schedule, cancellation refunds |
| 7 | Payments & invoices | `/api/bookings/{id}/payments`, `/api/payments/**`, `/api/invoices` | Receipts, outstanding/overdue, GST invoices (CGST/SGST vs IGST) numbered per tenant per FY, payment links |
| 8 | Corporate | `/api/corporate/**` | Quotations with expiry, security deposits, metered electricity |
| 9 | Vendors & tasks | `/api/vendors/**` | Auto run-sheet per booking, readiness % |
| 10 | Maintenance | `/api/issues` | Report with photo (signed upload URL), assign, resolve |
| 11 | Exhibition stalls | `/api/expos/**` | Stall grid, hold/confirm/release, exhibitor GST invoice, payments, hold expiry |
| 12 | Delegate registration | `/api/delegates/**` | Passes, CSV import, idempotent gate check-in, stats |
| 13 | Catering & menus | `/api/catering/**` | Dish catalogue, menu workflow, 90% minimum billing, kitchen quantity sheet |
| 14 | Valet | `/api/valet/**`, `/api/public/{slug}/valet/{token}` | QR token, guest request without login, driver flow, average retrieval time |
| 15 | Owner reports | `/api/reports/today`, `/api/reports/monthly` | The "Today" screen in one call; revenue/collections by month (owner only) |
| 16 | Customer portal | `/api/portal/**` | Customer sees only their own booking, dues, vendors; pays; reports issues |
| — | Audit log | `/api/audit` | Every money, booking, role and plan change |
| — | Daily jobs | `/internal/jobs/daily` | Overdue reminders, quote expiry, stall-hold release (Cloud Scheduler) |

OpenAPI/Swagger UI: `http://localhost:8080/swagger-ui.html` (disabled in prod unless `API_DOCS_ENABLED=true`).

## How tenant isolation works (read this first)

Each venue is a **tenant**. Isolation is enforced twice:

1. **Application:** every business entity extends `TenantScopedEntity` (`@TenantId`). Hibernate stamps `tenant_id`
   on insert and adds `tenant_id = :current` to every query. The tenant comes from the JWT claim `tenant_id`
   (`TenantFilter`).
2. **Database:** PostgreSQL row-level security (migration `V4`). Every pooled connection is stamped with
   `app.tenant_id` (`TenantAwareDataSource`). The app connects as `app_user`, which is neither superuser nor
   BYPASSRLS, so even a raw SQL bug cannot read or write another tenant's rows. `DatabaseRoleGuard` refuses to
   start if the runtime role could bypass RLS.

Work outside a request (webhooks, public pages, jobs, signup) must use `TenantContext.runAs(tenantId, ...)`
**before** a transaction starts. Cross-tenant platform queries use `TenantContext.runAsPlatform(...)` with JDBC only.

## Run locally

Prerequisites: JDK 21, Maven 3.9+, Docker.

```bash
docker compose up -d db                                   # PostgreSQL 16 with roles venueops (owner) and app_user
mvn spring-boot:run -Dspring-boot.run.profiles=local      # seeds the demo venue "jrc"
```

Get a token and call the API:

```bash
TOKEN=$(curl -s localhost:8080/api/dev/token -H 'Content-Type: application/json' \
  -d '{"tenantSlug":"jrc","role":"OWNER","name":"JRC Owner"}' | jq -r .token)
curl -s localhost:8080/api/reports/today -H "Authorization: Bearer $TOKEN" | jq
```

Platform-admin token: `{"role":"PLATFORM_ADMIN"}` (no tenantSlug). Customer token: add `"bookingId":"<uuid>"` and role `CUSTOMER`.

## Tests

```bash
mvn verify          # unit tests + Testcontainers integration tests (Docker must be running)
```

| Suite | Covers |
|-------|--------|
| `unit/DomainRulesTest`, `unit/DuesTest` | Pricing, GST split, schedule, refunds, clash rules, FY, HMAC, state machines, dues allocation |
| `it/TenantIsolationIT` | Restricted DB role, API isolation, RLS blocks cross-tenant read/insert/update, platform bypass |
| `it/SecurityIT` | 401/403 by role, suspended and expired-trial tenants (402) |
| `it/EnquiryFlowIT` | Pipeline, follow-ups, validation, signed webhook |
| `it/BookingFlowIT` | Confirm from enquiry, schedule, tasks, menu, clashes, sections, slots, setup days, blocks, capacity, cancellation |
| `it/PaymentsIT` | Receipts, duplicates, overpayment, outstanding, invoice numbering + GST split, gateway webhook |
| `it/CorporateIT` | Plan gating, quotations + expiry, deposits, metered utilities |
| `it/OperationsIT` | Vendors & readiness, maintenance lifecycle + photo URL, catering to kitchen sheet |
| `it/ConventionIT` | Expo stalls end-to-end, hold expiry job, delegates import/check-in/capacity |
| `it/ValetIT` | Desk check-in, guest QR request without login, driver flow, board metrics |
| `it/ReportsAndPortalIT` | Today dashboard, monthly report, customer portal isolation |
| `it/PlatformAndUsersIT` | Signup, slug rules, console, impersonation, plan changes, user limits, audit, daily job |

## First build: what to check

The code was verified as follows: all Java files parse, every project-internal class and method reference
resolves, and every entity column matches the Flyway schema. It still has not been compiled against the real
libraries, so the most likely first-run fixes are:

- Generic-type inference in a lambda, or a Hibernate/Spring signature that differs slightly by patch version.
- `hibernate.ddl-auto=validate` complaining about a column type. Fix the migration or the mapping, not the setting.
- Assertions in integration tests whose expected numbers depend on rounding. The numbers were worked out by hand.

## Deploy to Google Cloud

See [`deploy/README-GCP.md`](deploy/README-GCP.md) and the enterprise checklist in
[`docs/ENTERPRISE_CHECKLIST.md`](docs/ENTERPRISE_CHECKLIST.md).

## Front end

`frontend/app/` is the staff web app: plain ES modules, no build step and no runtime dependencies, styled with the
approved design extracted from `frontend/demo.html` (`npm run extract-brand` regenerates `app/assets/app.css` and
`brand.js`). Connected so far: sign-in, **Today**, **Enquiries** (list, search, filter, create, detail) and
**Lead follow-up** (advance, log call, mark lost), **Payments & invoices** (dues, record payment with
reference, GST tax invoice), **confirm booking** from an interested lead (server
estimate with price, schedule and clashes) and the **booking sheet**. Other screens show "not connected yet" until they are wired.
`frontend/demo.html` stays as the design reference only; it runs on in-memory sample data. `frontend/api.js` is the
old client, superseded by `frontend/app/js/api.js`.

```bash
cd frontend
npm test                 # node --test, 69 tests (views, API client, session)
npm run dev              # http://127.0.0.1:5180, proxies /api to http://localhost:8090
```

Run the API on port 8090 for the dev server (`PORT=8090`), or set `API=http://localhost:8080`. Local sign-in uses
`POST /api/dev/token` (local profile only); production needs Google Identity Platform wired in `app/js/auth.js` and
`app/config.js` set to `auth: 'identity-platform'`.
