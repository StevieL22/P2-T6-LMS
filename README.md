# P2-T6-LMS

## Project Overview

Learning Management System (LMS) developed by Team 6 as Project 2 for Revature training.

The application follows a monolithic full-stack architecture with a Spring Boot backend and a React frontend.

## Project Modules

- Member 1 — Identity and Access Management
- Member 2 — Course Management
- Member 3 — Learning Content and Delivery
- Member 4 — Enrollment and Assessment
- Member 5 — Reviews and Feedback
- Member 6 — Notifications and Reporting

## Technology Stack

- Frontend: Next.js App Router, React, TypeScript, CSS modules and Tailwind CSS.
- Backend: Spring Boot, Java 25, Spring Security/JWT, JPA and Flyway.
- Database: PostgreSQL.

## Local development (Windows PowerShell)

Prerequisites: Java 25 or newer, Node.js/npm, and a running PostgreSQL instance.
Create the `lms` database once, then configure the backend environment. The
development profile defaults to `jdbc:postgresql://localhost:5432/lms` and the
`postgres` username; set the password and a local JWT signing secret without
committing either value:

```powershell
$env:DB_PASSWORD = "your-local-postgres-password"
$bytes = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET_BASE64 = [Convert]::ToBase64String($bytes)
Set-Location backend
.\mvnw.cmd spring-boot:run
```

Flyway applies the database migrations at startup. The API is available at
`http://localhost:8080`; Swagger UI is at
`http://localhost:8080/swagger-ui/index.html`, and health is at
`http://localhost:8080/actuator/health`.

In another terminal:

```powershell
Set-Location frontend
npm install
npm run dev
```

The Next.js app is available at `http://localhost:3000`. Its default backend
origin is `http://localhost:8080`; override it in `frontend/.env.local` with
`NEXT_PUBLIC_API_URL` if needed.

## Integration notes

- Registration creates a LEARNER account. ADMIN and TRAINER test accounts must
  already exist with those roles.
- M3 content uses the M1 JWT session in the normal app. Learner access requires
  an existing eligible enrollment; this repository does not currently provide
  an enrollment endpoint.
- Course management requires a valid category ID. A category-list endpoint and
  category seed data are not currently provided.
- `DOCS/M3-guide.md` describes the isolated M3 demo profile and its test
  fixtures. Do not use its demo credentials outside the dedicated local demo.

## Tests

```powershell
Set-Location backend
.\mvnw.cmd clean test
.\mvnw.cmd verify

Set-Location ..\frontend
npm run lint
npx tsc --noEmit
npm test
npm run build
```

## Testing

Run backend tests with `cd backend` and `./mvnw clean test -Dspring.profiles.active=test`. From `frontend`, run `npm test` or `npm run test:coverage`; run Cypress with `npx cypress run` after starting the frontend.
