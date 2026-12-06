<#
M5 Reviews - run check (PowerShell, from anywhere):
    powershell -ExecutionPolicy Bypass -File DOCS\scripts\m5-run-check.ps1 [-WithPostgresTests] [-Port 8080]

What it does (nothing is written to disk except a log in %TEMP%):
  1. Asks for the PostgreSQL password with a hidden prompt; keeps it only in this process's env vars.
  2. (-WithPostgresTests) runs ReviewSchemaPostgresTest + ReviewFlowPostgresIntegrationTest
     (they create their own databases lms_m5_reviews_test / lms_m5_reviews_it).
  3. Re-creates a throwaway database lms_m5_run (never lms / lms_dev) and starts the backend with the
     dev profile: real Flyway migrations + Hibernate validate.
     Workaround for develop's shared config/DataSourceConfig (dev profile builds a MySQL DataSource
     with no URL): --app.datasource.mysql.url points it at the same database; it is never used.
  4. Waits for "Started LmsApplication", checks Swagger UI, the review paths in /v3/api-docs, the
     401 JSON of an unauthenticated call and the public 404 JSON of an unknown course.
  5. Stops the app and clears the password from the environment.
#>
param([switch]$WithPostgresTests, [int]$Port = 8080)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$backend = Join-Path $repo 'backend'
$psql = 'C:\Program Files\PostgreSQL\18\bin\psql.exe'
$db = 'lms_m5_run'
$log = Join-Path $env:TEMP 'm5-run-check.log'
$proc = $null

$secure = Read-Host 'PostgreSQL password for user postgres' -AsSecureString
$plain = [Runtime.InteropServices.Marshal]::PtrToStringBSTR([Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
$env:PGPASSWORD = $plain
$env:POSTGRES_PASSWORD = $plain
$env:DB_PASSWORD = $plain
$env:DB_USERNAME = 'postgres'
$env:DB_URL = "jdbc:postgresql://localhost:5432/$db"
$bytes = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET_BASE64 = [Convert]::ToBase64String($bytes)

function Show($label, $ok) {
    if ($ok) { Write-Host "[PASS] $label" -ForegroundColor Green } else { Write-Host "[FAIL] $label" -ForegroundColor Red }
}

try {
    Push-Location $backend
    if ($WithPostgresTests) {
        Write-Host '== Postgres tests (schema + full flow) ==' -ForegroundColor Cyan
        & .\mvnw.cmd -q test "-Dtest=ReviewSchemaPostgresTest,ReviewFlowPostgresIntegrationTest" "-Dsurefire.failIfNoSpecifiedTests=false"
        Show 'Postgres tests (see Tests run line above)' ($LASTEXITCODE -eq 0)
    }

    Write-Host "== Fresh database $db ==" -ForegroundColor Cyan
    & $psql -h localhost -U postgres -d postgres -v ON_ERROR_STOP=1 -q -c "DROP DATABASE IF EXISTS $db WITH (FORCE);" -c "CREATE DATABASE $db;"

    Write-Host "== Starting backend (dev profile) on port $Port, log: $log ==" -ForegroundColor Cyan
    $runArgs = "--server.port=$Port --app.datasource.mysql.url=$($env:DB_URL)"
    $proc = Start-Process -FilePath (Join-Path $backend 'mvnw.cmd') `
        -ArgumentList 'spring-boot:run', '"-Dspring-boot.run.profiles=dev"', "`"-Dspring-boot.run.arguments=$runArgs`"" `
        -WorkingDirectory $backend -RedirectStandardOutput $log -RedirectStandardError "$log.err" -PassThru -NoNewWindow

    $started = $false
    for ($i = 0; $i -lt 120; $i++) {
        Start-Sleep -Seconds 2
        if (Select-String -Path $log -Pattern 'Started LmsApplication' -Quiet) { $started = $true; break }
        if (Select-String -Path $log -Pattern 'APPLICATION FAILED TO START' -Quiet) { break }
    }
    Show 'Started LmsApplication (Flyway migrated, Hibernate validated)' $started
    if (-not $started) {
        Select-String -Path $log -Pattern 'APPLICATION FAILED|Description:|Caused by' | Select-Object -First 8 | ForEach-Object { $_.Line }
        return
    }
    Select-String -Path $log -Pattern 'Successfully applied|Started LmsApplication' | ForEach-Object { $_.Line }

    $base = "http://localhost:$Port"
    $swagger = & curl.exe -s -o NUL -w '%{http_code}' -L "$base/swagger-ui.html"
    Show "Swagger UI $base/swagger-ui.html -> $swagger" ($swagger -eq '200')

    $docs = & curl.exe -s "$base/v3/api-docs"
    Show 'api-docs lists POST /api/v1/enrolments/{enrolmentId}/reviews' ($docs -match '/api/v1/enrolments/\{enrolmentId\}/reviews')
    Show 'api-docs lists the moderation endpoints' ($docs -match '/api/v1/reviews/\{reviewId\}/approve')

    $body = Join-Path $env:TEMP 'm5-review-body.json'
    Set-Content -Path $body -Value '{"rating":5,"comment":"Clear explanations and great labs."}' -Encoding ascii
    $unauth = & curl.exe -s -i -X POST "$base/api/v1/enrolments/1/reviews" -H 'Content-Type: application/json' --data-binary "@$body"
    Write-Host ($unauth -join "`n")
    Show 'Unauthenticated POST -> 401 UNAUTHENTICATED JSON' (($unauth -join ' ') -match '401' -and ($unauth -join ' ') -match 'UNAUTHENTICATED')

    $summary = & curl.exe -s "$base/api/v1/courses/999999/rating-summary"
    Write-Host $summary
    Show 'Public endpoint reaches the database -> 404 COURSE_NOT_FOUND' ($summary -match 'COURSE_NOT_FOUND')
}
finally {
    if ($proc) {
        & taskkill.exe /PID $proc.Id /T /F | Out-Null
        Write-Host 'Backend stopped.' -ForegroundColor Cyan
    }
    Pop-Location
    Remove-Item Env:PGPASSWORD, Env:POSTGRES_PASSWORD, Env:DB_PASSWORD, Env:JWT_SECRET_BASE64 -ErrorAction SilentlyContinue
}
