locals {
  name = "venueops-${var.env}"
  apis = [
    "run.googleapis.com", "sqladmin.googleapis.com", "secretmanager.googleapis.com",
    "artifactregistry.googleapis.com", "cloudbuild.googleapis.com", "cloudscheduler.googleapis.com",
    "servicenetworking.googleapis.com", "compute.googleapis.com", "identitytoolkit.googleapis.com",
    "monitoring.googleapis.com", "logging.googleapis.com",
  ]
}

resource "google_project_service" "apis" {
  for_each           = toset(local.apis)
  service            = each.value
  disable_on_destroy = false
}

# ---------------- network (private Cloud SQL + Direct VPC egress from Cloud Run) ----------------
resource "google_compute_network" "vpc" {
  name                    = "${local.name}-vpc"
  auto_create_subnetworks = false
  depends_on              = [google_project_service.apis]
}

resource "google_compute_subnetwork" "run" {
  name          = "${local.name}-run"
  network       = google_compute_network.vpc.id
  region        = var.region
  ip_cidr_range = "10.10.0.0/24"
}

resource "google_compute_global_address" "sql_range" {
  name          = "${local.name}-sql-range"
  purpose       = "VPC_PEERING"
  address_type  = "INTERNAL"
  prefix_length = 20
  network       = google_compute_network.vpc.id
}

resource "google_service_networking_connection" "sql" {
  network                 = google_compute_network.vpc.id
  service                 = "servicenetworking.googleapis.com"
  reserved_peering_ranges = [google_compute_global_address.sql_range.name]
}

# ---------------- Cloud SQL for PostgreSQL 16 ----------------
resource "random_password" "db_owner" {
  length  = 32
  special = false
}

resource "random_password" "db_app" {
  length  = 32
  special = false
}

resource "random_password" "jobs_token" {
  length  = 40
  special = false
}

resource "google_sql_database_instance" "pg" {
  name                = "${local.name}-pg"
  database_version    = "POSTGRES_16"
  region              = var.region
  deletion_protection = true
  depends_on          = [google_service_networking_connection.sql]

  settings {
    tier              = var.db_tier
    edition           = "ENTERPRISE"
    availability_type = var.db_high_availability ? "REGIONAL" : "ZONAL"
    disk_autoresize   = true
    disk_type         = "PD_SSD"

    ip_configuration {
      ipv4_enabled    = false
      private_network = google_compute_network.vpc.id
      ssl_mode        = "ENCRYPTED_ONLY"
    }

    backup_configuration {
      enabled                        = true
      point_in_time_recovery_enabled = true
      start_time                     = "20:30" # 02:00 IST
      transaction_log_retention_days = 7
      backup_retention_settings {
        retained_backups = 30
      }
    }

    maintenance_window {
      day  = 7 # Sunday
      hour = 21 # 02:30 IST Monday
    }

    insights_config {
      query_insights_enabled  = true
      record_application_tags = true
    }

    database_flags {
      name  = "log_min_duration_statement"
      value = "500"
    }
  }
}

resource "google_sql_database" "venueops" {
  name     = "venueops"
  instance = google_sql_database_instance.pg.name
}

# Owner: runs Flyway migrations. The restricted runtime role app_user is created by deploy/gcp/bootstrap.sql.
resource "google_sql_user" "owner" {
  name     = "venueops"
  instance = google_sql_database_instance.pg.name
  password = random_password.db_owner.result
}

# ---------------- secrets ----------------
resource "google_secret_manager_secret" "s" {
  for_each  = toset(["db-owner-password", "db-app-password", "jobs-token"])
  secret_id = "venueops-${each.value}"
  replication {
    auto {}
  }
  depends_on = [google_project_service.apis]
}

resource "google_secret_manager_secret_version" "db_owner" {
  secret      = google_secret_manager_secret.s["db-owner-password"].id
  secret_data = random_password.db_owner.result
}

resource "google_secret_manager_secret_version" "db_app" {
  secret      = google_secret_manager_secret.s["db-app-password"].id
  secret_data = random_password.db_app.result
}

resource "google_secret_manager_secret_version" "jobs" {
  secret      = google_secret_manager_secret.s["jobs-token"].id
  secret_data = random_password.jobs_token.result
}

# ---------------- artifact registry, storage ----------------
resource "google_artifact_registry_repository" "repo" {
  location      = var.region
  repository_id = "venueops"
  format        = "DOCKER"
  depends_on    = [google_project_service.apis]
}

resource "google_storage_bucket" "uploads" {
  name                        = "${var.project_id}-${var.env}-uploads"
  location                    = var.region
  uniform_bucket_level_access = true
  public_access_prevention    = "enforced"
  versioning { enabled = true }
  cors {
    origin          = split(",", var.cors_allowed_origins)
    method          = ["PUT", "GET"]
    response_header = ["Content-Type"]
    max_age_seconds = 3600
  }
}

# ---------------- service accounts ----------------
resource "google_service_account" "api" {
  account_id   = "${local.name}-api"
  display_name = "VenueOps API (Cloud Run)"
}

resource "google_project_iam_member" "api_roles" {
  for_each = toset(["roles/cloudsql.client", "roles/logging.logWriter", "roles/monitoring.metricWriter",
                    "roles/cloudtrace.agent", "roles/firebaseauth.admin"])
  project  = var.project_id
  role     = each.value
  member   = "serviceAccount:${google_service_account.api.email}"
}

resource "google_secret_manager_secret_iam_member" "api_secrets" {
  for_each  = google_secret_manager_secret.s
  secret_id = each.value.id
  role      = "roles/secretmanager.secretAccessor"
  member    = "serviceAccount:${google_service_account.api.email}"
}

resource "google_storage_bucket_iam_member" "api_uploads" {
  bucket = google_storage_bucket.uploads.name
  role   = "roles/storage.objectAdmin"
  member = "serviceAccount:${google_service_account.api.email}"
}

# Lets the API sign GCS V4 URLs with its own identity (no key files).
resource "google_service_account_iam_member" "api_self_sign" {
  service_account_id = google_service_account.api.name
  role               = "roles/iam.serviceAccountTokenCreator"
  member             = "serviceAccount:${google_service_account.api.email}"
}

# ---------------- Cloud Run ----------------
resource "google_cloud_run_v2_service" "api" {
  name     = "venueops-api"
  location = var.region
  ingress  = "INGRESS_TRAFFIC_ALL" # put an external HTTPS LB + Cloud Armor in front and switch to INTERNAL_LOAD_BALANCER
  depends_on = [google_project_service.apis]

  template {
    service_account                  = google_service_account.api.email
    max_instance_request_concurrency = 80
    timeout                          = "60s"

    scaling {
      min_instance_count = var.min_instances
      max_instance_count = var.max_instances
    }

    vpc_access {
      egress = "PRIVATE_RANGES_ONLY"
      network_interfaces {
        network    = google_compute_network.vpc.id
        subnetwork = google_compute_subnetwork.run.id
      }
    }

    containers {
      image = var.image
      resources {
        limits            = { cpu = "1", memory = "1Gi" }
        cpu_idle          = true
        startup_cpu_boost = true
      }
      ports { container_port = 8080 }

      env {
        name  = "SPRING_PROFILES_ACTIVE"
        value = "prod"
      }
      env {
        name  = "DB_URL"
        value = "jdbc:postgresql://${google_sql_database_instance.pg.private_ip_address}:5432/venueops?sslmode=require"
      }
      env {
        name  = "DB_OWNER_USER"
        value = google_sql_user.owner.name
      }
      env {
        name  = "DB_APP_USER"
        value = "app_user"
      }
      env {
        name  = "DB_POOL_SIZE"
        value = "8"
      }
      env {
        name  = "JWT_ISSUER_URI"
        value = "https://securetoken.google.com/${var.project_id}"
      }
      env {
        name  = "JWT_AUDIENCE"
        value = var.project_id
      }
      env {
        name  = "CORS_ALLOWED_ORIGINS"
        value = var.cors_allowed_origins
      }
      env {
        name  = "UPLOADS_BUCKET"
        value = google_storage_bucket.uploads.name
      }
      env {
        name = "DB_OWNER_PASSWORD"
        value_source {
          secret_key_ref {
            secret  = google_secret_manager_secret.s["db-owner-password"].secret_id
            version = "latest"
          }
        }
      }
      env {
        name = "DB_APP_PASSWORD"
        value_source {
          secret_key_ref {
            secret  = google_secret_manager_secret.s["db-app-password"].secret_id
            version = "latest"
          }
        }
      }
      env {
        name = "JOBS_TOKEN"
        value_source {
          secret_key_ref {
            secret  = google_secret_manager_secret.s["jobs-token"].secret_id
            version = "latest"
          }
        }
      }

      startup_probe {
        http_get { path = "/actuator/health/readiness" }
        initial_delay_seconds = 10
        period_seconds        = 5
        failure_threshold     = 24
      }
      liveness_probe {
        http_get { path = "/actuator/health/liveness" }
        period_seconds = 30
      }
    }
  }

  lifecycle {
    ignore_changes = [template[0].containers[0].image, client, client_version]
  }
}

resource "google_cloud_run_v2_service_iam_member" "public" {
  name     = google_cloud_run_v2_service.api.name
  location = var.region
  role     = "roles/run.invoker"
  member   = "allUsers" # the API authenticates every call itself (JWT / HMAC / jobs token)
}

# ---------------- daily jobs ----------------
resource "google_service_account" "scheduler" {
  account_id   = "${local.name}-scheduler"
  display_name = "VenueOps Cloud Scheduler"
}

resource "google_cloud_scheduler_job" "daily" {
  name      = "${local.name}-daily"
  region    = var.region
  schedule  = "37 7 * * *" # 07:37 IST: reminders go out in the morning
  time_zone = "Asia/Kolkata"

  http_target {
    http_method = "POST"
    uri         = "${google_cloud_run_v2_service.api.uri}/internal/jobs/daily"
    headers     = { "X-Jobs-Token" = random_password.jobs_token.result }
    oidc_token {
      service_account_email = google_service_account.scheduler.email
    }
  }
  retry_config { retry_count = 3 }
  depends_on = [google_project_service.apis]
}

# ---------------- Identity Platform (logins, SSO, phone OTP for customers) ----------------
resource "google_identity_platform_config" "auth" {
  project                  = var.project_id
  autodelete_anonymous_users = true
  sign_in {
    email {
      enabled           = true
      password_required = true
    }
    phone_number { enabled = true }
  }
  multi_tenant { allow_tenants = true } # one Identity Platform tenant per enterprise customer for SAML/OIDC SSO
  depends_on = [google_project_service.apis]
}
