<#
M5 Reviews - start the REAL backend for the demo on an in-memory H2 database (no PostgreSQL password needed).
    powershell -ExecutionPolicy Bypass -File DOCS\scripts\m5-demo-h2.ps1

What you get: the real Spring Boot app (M1 login + JWT, M5 security, M6 notifications) on http://localhost:8080,
Hibernate creates the tables, DOCS/m5-demo/h2-bootstrap.sql adds course/enrollment + roles, and
DOCS/m5-demo/m5-demo-seed.sql adds the demo users, courses, enrolments and reviews.
Data lives in memory: stop the app (Ctrl+C) and start it again for a fresh demo.

Nothing is written to disk; settings are only environment variables of this PowerShell process.
Uses the "test" profile (H2 settings from application-test.properties) and the test classpath (H2 driver).
#>
$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$backend = Join-Path $repo 'backend'
$demo = (Join-Path $repo 'DOCS\m5-demo') -replace '\\', '/'

$env:SPRING_DATASOURCE_URL = 'jdbc:h2:mem:m5demo;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS monolith'
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'create'
$env:SPRING_JPA_DEFER_DATASOURCE_INITIALIZATION = 'true'
$env:SPRING_SQL_INIT_MODE = 'always'
$env:SPRING_SQL_INIT_SCHEMA_LOCATIONS = "file:$demo/h2-bootstrap.sql"
$env:SPRING_SQL_INIT_DATA_LOCATIONS = "file:$demo/m5-demo-seed.sql"
$env:APP_CORS_ALLOWED_ORIGINS = 'http://localhost:3000'
$bytes = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET_BASE64 = [Convert]::ToBase64String($bytes)

Write-Host 'Starting the backend on H2 with the M5 demo data (Ctrl+C to stop)...' -ForegroundColor Cyan
Write-Host 'Demo logins: see DOCS/M5-DEMO.md (password ReviewDemo2026!)' -ForegroundColor Cyan
Push-Location $backend
try {
    & .\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=test' '-Dspring-boot.run.useTestClasspath=true'
}
finally {
    Pop-Location
}
