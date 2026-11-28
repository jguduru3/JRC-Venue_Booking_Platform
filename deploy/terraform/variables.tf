variable "project_id" {
  type        = string
  description = "GCP project id, e.g. venueops-prod"
}

variable "region" {
  type    = string
  default = "asia-south1" # Mumbai — Indian data residency
}

variable "env" {
  type    = string
  default = "prod"
}

variable "image" {
  type        = string
  description = "Container image for the first deploy; Cloud Build updates it afterwards."
  default     = "us-docker.pkg.dev/cloudrun/container/hello"
}

variable "db_tier" {
  type    = string
  default = "db-custom-2-7680" # 2 vCPU / 7.5 GB; start smaller for staging (db-custom-1-3840)
}

variable "db_high_availability" {
  type    = bool
  default = true
}

variable "cors_allowed_origins" {
  type    = string
  default = "https://app.example.com"
}

variable "min_instances" {
  type    = number
  default = 1
}

variable "max_instances" {
  type    = number
  default = 20
}
