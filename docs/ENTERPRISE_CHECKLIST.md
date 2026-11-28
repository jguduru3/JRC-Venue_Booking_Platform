# Enterprise-grade SaaS on GCP: checklist for VenueOps

Legend: **[x]** done in this codebase · **[~]** started (an interface or stand-in exists, or it needs configuration) · **[ ]** to do

Work through the sections in order. Sections 1–4 must be finished before the first paying venue goes live.
Sections 5–9 must be finished before you sell to large groups (hotel chains, convention-centre operators).

---

## 1. Get it running (this week)

- [ ] `mvn verify` passes on a developer machine. Fix any compile errors left over from the unverified first build (see README).
- [ ] The app starts with `docker compose up -d db` + the `local` profile, and the demo tenant `jrc` loads.
- [ ] Every screen in `frontend/demo.html` is wired to `frontend/api.js` and the in-memory sample data `S` is removed.
- [ ] A staging project (`venueops-staging`) is deployed with Terraform. `bootstrap.sql` has been run there, and Cloud Build deploys `main`.
- [ ] A smoke test runs against staging after every deploy: sign up a venue, create a hall, enquiry, booking, payment and invoice, then call `/today`.

## 2. Multi-tenancy and data isolation

- [x] Every business row carries `tenant_id`; Hibernate `@TenantId` filters all ORM queries.
- [x] PostgreSQL row-level security on every tenant table, with `FORCE` set; the runtime role is NOBYPASSRLS.
- [x] Every connection checkout is stamped with the tenant (`TenantAwareDataSource`).
- [x] Startup guard `DatabaseRoleGuard` refuses a role that can bypass RLS.
- [x] Integration tests prove that cross-tenant reads, inserts and updates fail at the database.
- [x] Per-tenant sequences for invoices, receipts, booking references and valet tokens.
- [ ] The `tenants` table is readable and writable by `app_user`. Move tenant updates behind a separate platform role or a `SECURITY DEFINER` function.
- [ ] Composite indexes beginning with `tenant_id` on every high-traffic query. Verify with `EXPLAIN` on staging data at 100× scale.
- [ ] Dedicated-database tier for enterprise customers. Route by `tenant.plan == ENTERPRISE` to a separate DataSource; the code shape allows it.
- [ ] Tenant data export (all tables, JSON/CSV) and hard delete on contract end. Both are required by the DPDP Act and by enterprise contracts.
- [ ] Noisy-neighbour protection: per-tenant rate limits and query timeouts (`statement_timeout` per role).

## 3. Identity, access and security

- [x] Stateless JWT resource server; prod validates Google Identity Platform issuer and audience.
- [x] Role-based access control on every endpoint (`@PreAuthorize`), and owner-only money settings.
- [x] Customer portal tokens are restricted to one booking.
- [x] Platform-admin impersonation via `X-Tenant-ID`; changes the platform admin makes inside a tenant are written to that tenant's audit log.
- [x] HMAC-signed webhooks with constant-time compare. Job endpoint protected by a token.
- [x] Security headers (HSTS, CSP, frame-ancestors) and a CORS allow-list.
- [~] `IdentityProvisioner`: replace `LoggingIdentityProvisioner` with a Firebase Admin SDK adapter (`createUser`, `setCustomUserClaims({tenant_id, roles})`, email sign-in link).
- [ ] Customer phone-OTP login. Map the phone number to the customer's booking and set the `booking_id` claim.
- [ ] SSO for enterprise tenants: Identity Platform multi-tenancy with one IdP tenant per customer, SAML/OIDC (Azure AD, Google Workspace), and optional SCIM provisioning.
- [ ] MFA required for OWNER and PLATFORM_ADMIN.
- [ ] Token revocation on user deactivation: check `auth_time` against `revokeRefreshTokens`, or keep a short token TTL plus an `active` check.
- [ ] Cloud Armor: OWASP CRS rules, bot management, and rate limits on `/api/public/**` and `/api/webhooks/**`.
- [ ] Webhook replay protection: timestamp header with a 5-minute window, plus a store of processed event ids.
- [ ] Idempotency-Key support on POST payment and booking endpoints. The header is already allowed in CORS.
- [ ] Dependency and container scanning in CI (OWASP dependency-check or Artifact Analysis), plus Dependabot/Renovate.
- [ ] Annual third-party penetration test; fix findings before enterprise sales.
- [ ] Secrets only in Secret Manager. Rotation runbook; no secrets in Terraform state (move the scheduler token to OIDC-only auth).

## 4. Payments, GST and money correctness

- [x] Money is `BigDecimal` with HALF_UP rounding, and totals reconcile exactly. Schedules sum to the booking total.
- [x] GST: 18%, CGST+SGST within the state, IGST across states using the GSTIN state code.
- [x] Invoice numbers are sequential per tenant per Indian FY and never reused (atomic upsert counter).
- [x] Overpayment and duplicate-reference guards; audit entries for every payment.
- [~] `PaymentGateway`: implement a Razorpay or Cashfree adapter (payment links, webhook signature verification, refunds).
- [ ] Make the gateway webhook idempotent: return 200 for an already-recorded `gatewayPaymentId` instead of 409.
- [ ] Credit notes for cancellations and booked-stall releases. Invoices must never be edited.
- [ ] HSN/SAC codes on invoice lines; e-invoicing (IRN/QR via GSP) for tenants above the turnover threshold.
- [ ] Invoice PDF rendering (server-side) stored in GCS, and WhatsApp/email delivery.
- [ ] Refund workflow with approval (OWNER) and gateway refund call.
- [ ] Daily reconciliation report: payments recorded vs gateway settlements.
- [ ] Your own SaaS billing: subscription plans in Razorpay Subscriptions or Stripe, dunning, and auto-suspension when payment fails. `TenantStatus` already exists.

## 5. Integrations (built to plug in)

- [~] `NotificationGateway`: WhatsApp Business (Meta Cloud API or a BSP such as Gupshup/Interakt) with approved templates per tenant; SMS via a DLT-registered sender; email via SendGrid or SES.
- [ ] Transactional outbox for notifications (a table plus a dispatcher), so messages survive crashes and retries.
- [~] `StorageService`: GCS V4 signed URLs. Use the bucket from `UPLOADS_BUCKET` and sign with the service account (IAM signBlob).
- [ ] AI voice agent and WhatsApp bot post to `/api/webhooks/{slug}/enquiries` (contract documented in `WebhookController`).
- [ ] Per-tenant integration settings screen (keys stored in Secret Manager, referenced by tenant).

## 6. Reliability, scale and performance

- [x] Stateless Cloud Run service (autoscaling 1–20), startup/liveness probes, graceful shutdown, virtual threads.
- [x] Cloud SQL regional HA, automated backups (30 retained), point-in-time recovery, private IP, SSL only.
- [x] Optimistic locking (`@Version`) on every entity; stale updates return 409.
- [ ] Load test (k6 or Gatling): 500 venues, peak wedding season, 50 req/s. Set Cloud Run concurrency and the DB pool from the results.
- [ ] Connection budget: `max_instances × DB_POOL_SIZE` below the Cloud SQL `max_connections`, minus headroom. Consider PgBouncer or Cloud SQL Managed Connection Pooling.
- [ ] Read replica for reports once dashboards get heavy.
- [ ] Caching for read-mostly data (halls, plans, dish catalogue), e.g. Memorystore or per-instance Caffeine with short TTLs.
- [ ] Disaster recovery: cross-region backup copy; documented RTO 4 h and RPO 15 min; a restore drill every quarter.
- [ ] SLOs: 99.9% availability and p95 < 400 ms on `/api/reports/today`, with error-budget alerts.

## 7. Observability and operations

- [x] Actuator health, readiness and liveness; Prometheus metrics endpoint (platform-admin only).
- [x] Audit log of business-critical actions per tenant.
- [ ] Structured JSON logs with `tenant_id`, `user`, `traceId` in every line (logback JSON encoder, or Spring Boot 3.4 structured logging).
- [ ] Cloud Trace via OpenTelemetry (micrometer-tracing-bridge-otel).
- [ ] Cloud Monitoring dashboards and alerts: 5xx rate, p95 latency, DB CPU and connections, failed daily jobs, webhook failures.
- [ ] Error tracking (Sentry or Error Reporting) with tenant tagging.
- [ ] Per-tenant usage metrics (bookings, messages sent, storage) for billing and the platform console.
- [ ] On-call runbooks for: DB failover, bad deploy, a tenant reporting wrong data, WhatsApp provider outage.

## 8. Compliance and governance (India and enterprise)

- [x] Data residency: asia-south1.
- [ ] DPDP Act 2023: privacy notice, consent capture for guest and customer phone numbers, a data-principal request process (access, correct, erase), breach notification within the statutory window.
- [ ] Data Processing Agreement and Master Subscription Agreement templates for venues.
- [ ] Retention policy: financial records 8 years (GST); purge enquiry personal data after N months if no booking was made.
- [ ] ISO 27001 / SOC 2 roadmap: access reviews, change management (PR reviews and protected `main`), vendor risk, security training.
- [ ] Column-level encryption (Cloud KMS) for sensitive fields such as phone numbers and GSTIN, if a customer requires it.
- [ ] Immutable audit log export to BigQuery or a locked GCS bucket.

## 9. Product completeness for enterprise buyers

- [ ] Multi-venue groups: one customer that owns several venues (a parent tenant with child venues, plus cross-venue reports).
- [ ] Configurable rules per tenant: payment schedule percentages, cancellation tiers, GST rates, minimum plates, in-house discount. They are constants today.
- [ ] Custom roles and permissions beyond the fixed set.
- [ ] Localisation: Telugu and English UI strings served from the API; Hindi next.
- [ ] Public API with per-tenant API keys and published OpenAPI docs, for customers' ERPs.
- [ ] Mobile apps (PWA first) for coordinators, valet drivers and the gate check-in scanner, with offline-tolerant check-in.
- [ ] Data import tools (existing bookings from Excel) for onboarding.

## 10. Delivery process

- [x] Infrastructure as code (Terraform) and CI/CD (Cloud Build: test, build, push, deploy).
- [x] Flyway versioned migrations, with `ddl-auto=validate`.
- [ ] Separate staging and prod projects, with promotion by image digest (no rebuild for prod).
- [ ] Zero-downtime migration rules: expand, migrate, contract; never drop or rename a column in the same release.
- [ ] Feature flags per tenant (plan-based already; add a flags table for gradual rollouts).
- [ ] Branch protection, required reviews and required CI on `main`.
