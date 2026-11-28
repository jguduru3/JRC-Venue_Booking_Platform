# Deploying VenueOps to Google Cloud

Target: **asia-south1 (Mumbai)**, which keeps venue data in India.

```
Users ── HTTPS ──> [ External HTTPS LB + Cloud Armor (recommended) ] ──> Cloud Run: venueops-api (1..20 instances)
                                                                          │  Direct VPC egress
                                                                          ▼
                                                     Cloud SQL PostgreSQL 16 (private IP, HA, PITR)
Cloud Scheduler ── daily ──> /internal/jobs/daily     Secret Manager · GCS uploads · Identity Platform · Cloud Logging/Monitoring
```

## One-time setup per environment (staging, then prod)

1. **Project and billing:** create `venueops-staging` and `venueops-prod` and link billing.
2. **Terraform:**
   ```bash
   cd deploy/terraform
   cp terraform.tfvars.example terraform.tfvars   # set project_id, cors origins
   terraform init && terraform apply
   ```
   This creates the VPC, private Cloud SQL (HA, backups, PITR), secrets, the Artifact Registry repo, the uploads
   bucket, service accounts, the Cloud Run service (placeholder image), the daily Cloud Scheduler job and the
   Identity Platform config.
3. **Restricted DB role:** connect to the `venueops` database as user `venueops` (Cloud SQL Studio, or
   `cloud-sql-proxy` + `psql`) and run `deploy/gcp/bootstrap.sql`. Use the password stored in the secret
   `venueops-db-app-password`:
   ```bash
   gcloud secrets versions access latest --secret venueops-db-app-password
   ```
4. **CI/CD (GitHub Actions, `.github/workflows/ci-cd.yml`):** every push and pull request runs the backend tests
   (PostgreSQL 16 via Testcontainers), the frontend tests and a container build. Deployment to Cloud Run runs on
   pushes to `main` once these are set in the GitHub repository (Settings → Secrets and variables → Actions):
   - variables `GCP_PROJECT_ID` and `GCP_REGION` (`asia-south1`);
   - secrets `GCP_WORKLOAD_IDENTITY_PROVIDER` and `GCP_DEPLOY_SERVICE_ACCOUNT`.

   Create the Workload Identity pool and provider for GitHub, restricted to this repository, so no service-account
   key is ever stored:
   ```bash
   gcloud iam workload-identity-pools create github --location=global
   gcloud iam workload-identity-pools providers create-oidc github --location=global --workload-identity-pool=github      --issuer-uri=https://token.actions.githubusercontent.com      --attribute-mapping=google.subject=assertion.sub,attribute.repository=assertion.repository      --attribute-condition="assertion.repository=='jguduru3/JRC-Venue_Booking_Platform'"
   ```
   Give the deploy service account `roles/run.admin`, `roles/iam.serviceAccountUser` (on the API service account) and
   `roles/artifactregistry.writer`, and allow the pool to impersonate it (`roles/iam.workloadIdentityUser`). Add
   required reviewers to the `production` environment in GitHub for a manual approval before each deploy.
   `cloudbuild.yaml` remains as an alternative if you prefer a Cloud Build trigger.
5. **First deploy:** push to `main`. The pipeline runs the tests, builds the image and deploys. On startup Flyway
   migrates the database and `DatabaseRoleGuard` confirms that row-level security applies to the runtime role.
6. **Identity Platform:** enable the Email/Password and Phone providers. Add the web app's domain to the authorised
   domains. Then implement the `IdentityProvisioner` adapter with the Firebase Admin SDK so that inviting a user sets
   the custom claims `tenant_id` and `roles` (see the checklist).
7. **Domain and edge:** put an external HTTPS load balancer with a serverless NEG in front of Cloud Run, attach a
   managed certificate for `api.<your-domain>`, add a Cloud Armor policy (OWASP rules plus rate limits on
   `/api/public/**` and `/api/webhooks/**`), then set Cloud Run ingress to *internal and load balancer*.

## Day-2 operations

| Task | How |
|------|-----|
| Roll back | `gcloud run services update-traffic venueops-api --to-revisions=<rev>=100` |
| Scale | Change `min_instances`/`max_instances` (Terraform). Keep `DB_POOL_SIZE × max_instances` under the Cloud SQL connection limit |
| Restore DB | Cloud SQL point-in-time recovery into a new instance, then repoint `DB_URL` |
| Rotate DB password | Add a new secret version, `ALTER ROLE app_user PASSWORD ...`, redeploy |
| Logs | Cloud Logging, filter `resource.labels.service_name="venueops-api"` |
| Daily jobs | Cloud Scheduler → `venueops-prod-daily` → *Force run* |
