output "api_url" {
  value = google_cloud_run_v2_service.api.uri
}

output "db_private_ip" {
  value = google_sql_database_instance.pg.private_ip_address
}

output "db_instance" {
  value = google_sql_database_instance.pg.connection_name
}

output "artifact_repo" {
  value = "${var.region}-docker.pkg.dev/${var.project_id}/${google_artifact_registry_repository.repo.repository_id}"
}

output "uploads_bucket" {
  value = google_storage_bucket.uploads.name
}
