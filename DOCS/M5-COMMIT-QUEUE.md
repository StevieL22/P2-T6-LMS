# M5 Reviews - commit queue (Part 2)

## Backend verification results (2026-12-04, before the frontend work)

**(a) `.\mvnw.cmd clean verify`**
- Whole project: **287 tests, 0 failures, 19 errors, 1 skipped**.
  - All 19 errors are in M6's `notification.NotificationApiTest` and are **NOT caused by M5**: the same
    19 errors happen on a clean export of commit 0d6c4f4 (develop + cleanup, no Part 2 code).
    Cause: `@WebMvcTest` auto-includes every `Converter` bean, so M1's `LmsJwtAuthenticationConverter`
    is loaded and asks for `UserRepository`, which a web slice does not have. See "Needs Bhavik" #1.
  - Because of those errors, a plain `verify` stops at the test phase. With
    `.\mvnw.cmd clean verify -Dmaven.test.failure.ignore=true` the build reaches JaCoCo:
    **BUILD SUCCESS - project line coverage 95.7% (1109/1159) passes the shared 0.951 gate.**
- **M5 Reviews: 102 tests, 0 failures, 0 errors, 1 skipped** (the Postgres flow test, no
  POSTGRES_PASSWORD here; `ReviewSchemaPostgresTest` is skipped the same way).
- JaCoCo, review module: **99.1% lines (460/464)**; `review.application.service` **100% (231/231)**;
  repository, security, events, exceptions, mapper, DTOs, entity 100%; presentation 93.5%.
- M1 identity: 140 tests, all pass.

**(b) `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"`**
- Found on develop (not M5): the dev profile **cannot start for anyone** - the shared
  `config/DataSourceConfig` (@Profile dev) always builds a second "MySQL" DataSource, and no
  `app.datasource.mysql.*` settings exist any more ("Failed to configure a DataSource: 'url' attribute
  is not specified"). See "Needs Bhavik" #2.
- With a command-line-only workaround (`--app.datasource.mysql.url=<same postgres url>`, no file changed)
  and Flyway skipped (I do not have the DB password):
  **"Started LmsApplication in 10.7 seconds"**, Swagger UI **HTTP 200**, `/v3/api-docs` lists all 12
  review operations, and an unauthenticated `POST /api/v1/enrolments/11/reviews` returned:
  ```
  HTTP/1.1 401
  X-Trace-Id: fd77564e-df74-468b-92e7-7b4ce5c05e5e
  {"timestamp":"2026-12-04T20:48:50.906276200Z","status":401,"error":"Unauthorized","code":"UNAUTHENTICATED",
   "message":"Sign in first: the access token is missing, invalid or expired.",
   "path":"/api/v1/enrolments/11/reviews","validationErrors":{},"traceId":"fd77564e-df74-468b-92e7-7b4ce5c05e5e"}
  ```
  App stopped afterwards (port free).
- **Full proof with your database (Flyway + validate + the 2 Postgres test classes) - run yourself:**
  `powershell -ExecutionPolicy Bypass -File DOCS\scripts\m5-run-check.ps1 -WithPostgresTests`
  (hidden password prompt, throwaway databases lms_m5_run / lms_m5_reviews_test / lms_m5_reviews_it,
  never lms or lms_dev).

**(c) Reports**
- JaCoCo HTML: `backend\target\site\jacoco\index.html` (CSV: `backend\target\site\jacoco\jacoco.csv`).
- Test count: 287 total in the project, of which **102 are M5 review tests**
  (unit 53 = ReviewService 30, moderation 11, trainer 7, M6 bridge 3, reviewer names 2;
  repository/gateways 18; API + security 28; OpenAPI 1; full flow 1 H2 + 1 Postgres (skipped)).
  `ReviewSchemaPostgresTest` (7 more) is skipped as a whole class without POSTGRES_PASSWORD.

## Needs Bhavik (shared files / other modules - I did not touch them)
1. **M6 test broken on develop** - `backend/src/test/java/com/revature/lms/notification/NotificationApiTest.java`:
   add `@MockitoBean private com.revature.lms.identity.repository.UserRepository userRepository;` and
   `@MockitoBean private com.revature.lms.identity.application.service.UserRoleService userRoleService;`
   (or tell M6). Until then plain `.\mvnw.cmd verify` fails on those 19 errors.
2. **Dev profile cannot start (shared)** - `backend/src/main/java/com/revature/lms/config/DataSourceConfig.java`
   (M3, @Profile dev) builds `mysqlDataSource` from `app.datasource.mysql.*`, which no properties file
   defines since develop moved to .properties. Fix options for the team: delete the MySQL beans (MySQL is
   not used), or add `app.datasource.mysql.url=...` to application-dev.properties. Until then start with
   `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev" "-Dspring-boot.run.arguments=--app.datasource.mysql.url=jdbc:postgresql://localhost:5432/lms"`.
3. Your local database: develop's default is `jdbc:postgresql://localhost:5432/lms`. If an old `lms`
   database still has the assessment V5_1/V5_2/V5_3 rows in `flyway_schema_history`, Flyway will refuse
   my new V5_1 - drop and recreate that database (or use a new one via DB_URL).

## How to apply the queue
Each patch is a separate commit, in order. From the repo root in PowerShell:
```powershell
git apply --cached .git/m5-queue-reviews/NN-name.patch
git commit -m "<message below>"
```
Your working tree already contains the final state, so after the last patch `git status` must be clean
(except files listed as not committed).

| # | Patch | Kind | Commit message |
|---|---|---|---|
| 01 | 01-docs-integration-notes.patch | docs | `M5 docs: integration notes updated after develop pull (M1 + M6 on develop)` |
| 02 | 02-red-B1-schema-repository-gateways.patch | red | `M5 test(red): review schema V5_1, repository queries, enrolment/course gateways, Postgres schema test` |
| 03 | 03-green-B1-schema-repository-gateways.patch | green | `M5 feat(green): V5_1 review migration (identity, course/user copy, rules), repository, JDBC gateways` |
| 04 | 04-red-B2-services-events.patch | red | `M5 test(red): review, moderation and trainer services, events, M6 notification bridge, reviewer names` |
| 05 | 05-green-B2-services-events.patch | green | `M5 feat(green): review services (create/edit/delete/list/summary), moderation, trainer feedback, events, M6 bridge` |
| 06 | 06-red-B3-api-security-errors-swagger.patch | red | `M5 test(red): review API, security chain (401 vs 403 with real JWTs), error JSON, Swagger` |
| 07 | 07-green-B3-api-security-errors-swagger.patch | green | `M5 feat(green): review controllers, own security chain on review URLs, scoped error handler, Swagger docs` |
| 08 | 08-test-B4-integration-flow-h2-postgres.patch | test | `M5 test: full review flow integration test on H2 and PostgreSQL (Flyway + validate)` |
| 09 | 09-docs-backend-results-run-check.patch | docs | `M5 docs: backend verification results, run-check script, commit queue` |
