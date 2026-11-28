# One-time local setup when the postgres superuser password is unknown (native Windows PostgreSQL 16).
# Run in an ELEVATED PowerShell:  powershell -ExecutionPolicy Bypass -File deploy\local\reset-local-postgres.ps1
# It temporarily trusts localhost logins, creates a superuser login for you plus the app roles and
# databases, then restores the original pg_hba.conf (also on failure) and restarts the service.
param(
    [string]$AdminUser = "Admin",
    [string]$Service = "postgresql-x64-16",
    [string]$PgHome = "C:\Program Files\PostgreSQL\16",
    [int]$Port = 5433
)
$ErrorActionPreference = "Stop"
$sec = Read-Host "New password for PostgreSQL login '$AdminUser'" -AsSecureString
$pw = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec))

$hba = Join-Path $PgHome "data\pg_hba.conf"
$bak = "$hba.bak-venueops"
$psql = Join-Path $PgHome "bin\psql.exe"
Copy-Item $hba $bak -Force
try {
    (Get-Content $hba) -replace '^(host\s+all\s+all\s+(127\.0\.0\.1/32|::1/128)\s+)scram-sha-256', '${1}trust' |
        Set-Content $hba -Encoding ascii
    Restart-Service $Service
    Start-Sleep -Seconds 3

    $pwSql = $pw.Replace("'", "''")
    $userSql = $AdminUser.Replace('"', '""')
    $sql = @"
DO `$`$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '$AdminUser') THEN
    CREATE ROLE "$userSql" LOGIN SUPERUSER CREATEDB CREATEROLE PASSWORD '$pwSql';
  ELSE
    ALTER ROLE "$userSql" LOGIN SUPERUSER PASSWORD '$pwSql';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'venueops') THEN
    CREATE ROLE venueops LOGIN PASSWORD 'venueops' NOSUPERUSER CREATEDB;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'app_user') THEN
    CREATE ROLE app_user LOGIN PASSWORD 'app_password' NOSUPERUSER NOBYPASSRLS;
  END IF;
END `$`$;
SELECT 'CREATE DATABASE venueops OWNER venueops' WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname='venueops') \gexec
SELECT 'CREATE DATABASE venueops_test OWNER venueops' WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname='venueops_test') \gexec
GRANT CONNECT ON DATABASE venueops TO app_user;
GRANT CONNECT ON DATABASE venueops_test TO app_user;
SELECT rolname, rolsuper, rolbypassrls FROM pg_roles WHERE rolname IN ('$AdminUser','venueops','app_user') ORDER BY 1;
"@
    $sql | & $psql -h 127.0.0.1 -p $Port -U postgres -d postgres -v ON_ERROR_STOP=1
    if ($LASTEXITCODE -ne 0) { throw "psql failed" }
    Write-Host "Roles and databases ready." -ForegroundColor Green
}
finally {
    Copy-Item $bak $hba -Force
    Restart-Service $Service
    Write-Host "pg_hba.conf restored and service restarted."
}
