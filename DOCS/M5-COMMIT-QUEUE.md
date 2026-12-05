# M5 Reviews - commit queue (Part 2)

## Results (2026-12-04, final run)

**Live demo works against the REAL backend with real M1 logins** (see DOCS/M5-DEMO.md):
learner logs in -> "Courses you can review" -> writes a review -> logs out -> admin approves it and rejects
another with a reason -> course page shows the new average (4.5, 2 reviews) -> trainer sees only own courses.

| Check | Result |
|---|---|
| Backend M5 tests (`-Dtest="com.revature.lms.review.**"`) | **103 run, 0 failures, 0 errors, 1 skipped** (counted in the full verify) (Postgres flow; `ReviewSchemaPostgresTest` skips too without POSTGRES_PASSWORD) |
| `.\mvnw.cmd clean verify` (whole project) | 288 tests: identity 140/0 errors, review 103/0 errors (1 skipped), app 1/0, notification 43 with **19 errors in M6 `NotificationApiTest`** (not mine, see Needs Bhavik #4; fixed on develop). JaCoCo: "All coverage checks have been met" |
| JaCoCo (backend\target\site\jacoco\index.html) | Review module **99.2% lines** (468/472), review services **100%** (237/237), review controllers 93.5%; whole project 95.7% (gate 0.951 met) |
| Frontend Jest, M5 suites (src/tests/reviews) | **52 passed** (5 suites); M5 files 99.0% lines, 92.8% branches |
| Frontend Jest, whole project (`npm test`) | **113 passed** (9 suites); project 70.3% lines |
| `npx tsc --noEmit`, `npx eslint` on M5 files | clean |
| Cypress real backend (`cypress/e2e/reviews/review-demo-flow.cy.ts`) | **7/7 passing** |
| Cypress mock mode (`review-mock-flow.cy.ts`, `--expose M5_MODE=mock`) | **4/4 passing** |
| App starts, Swagger, 401 JSON | `Started LmsApplication`; Swagger UI 200; 12 review operations in /v3/api-docs; unauthenticated call -> `401 {"code":"UNAUTHENTICATED",...,"traceId":...}`; learner on moderation -> `403 ACCESS_DENIED` |
| Merge check with latest develop **2558497** (M2 merged) | `git merge-tree` of my full working tree: **no conflicts**. The merged result built in a scratch folder: **123 tests, 0 failures, 0 errors** (all review tests + LmsApplicationTests + NotificationApiTest) |

How the E2E was run (nothing installed, no shared file edited):
- Backend: the real app on in-memory H2 + DOCS/m5-demo seed (`DOCS\scripts\m5-demo-h2.ps1`), because I don't
  have the Postgres password. Same code, same security, same JWTs.
- Frontend: your `npm run dev` (PID 2068, mock mode) was already on :3000, so I did not stop it. Mock spec ran
  against it. The real-mode spec ran against a temporary copy on :3001 with `NEXT_PUBLIC_USE_MOCKS=false`
  (`--config baseUrl=...` on the command line only; copy deleted afterwards).
- Screenshots (12 real + 3 mock): `frontend\cypress\screenshots\review-demo-flow.cy.ts\01-...png` ... `12-...png`,
  `frontend\cypress\screenshots\review-mock-flow.cy.ts\mock-0*.png`.
  Videos: `frontend\cypress\videos\review-demo-flow.cy.ts.mp4` (real run), `review-mock-flow.cy.ts (1).mp4` (mock run).
  Both folders are git-ignored.

## Needs Bhavik (other modules / shared files - I did not touch them)
1. **Develop frontend is broken by M2 (critical for the merged demo):** develop now has a root `frontend/app/`
   folder (M2's App.tsx, Courses.tsx, ...). Next.js docs: "`src/app` ... will be ignored if `app` ... are present in
   the root directory" -> on develop every `src/app` page (M1 login, dashboards, notifications, M5 reviews) is gone.
   Fix (M2): move `frontend/app/*` into `frontend/src/app/courses/...` (and their components under
   `src/components/courses/`), then delete `frontend/app/`. Also `react-router` in package.json is not needed in Next.
2. **M2 entity vs PostgreSQL:** `Course.courseId` is `GenerationType.IDENTITY`, but V1's `course.course_id` has no
   identity -> creating a course through M2 will fail on PostgreSQL. M2 needs a V2_x/V3 migration adding identity
   (like M1's V2 did for user). M5 is not affected (I only read the table).
3. **Dev profile can't start (shared, still on develop):** `config/DataSourceConfig` (@Profile dev) builds a
   "MySQL" DataSource from `app.datasource.mysql.*`, which no properties file defines. Workaround (command line
   only): `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev" "-Dspring-boot.run.arguments=--app.datasource.mysql.url=jdbc:postgresql://localhost:5432/lms"`.
   Team fix: delete the MySQL beans or add `app.datasource.mysql.url=...` to application-dev.properties.
4. **On my branch before you pull develop:** M6's `NotificationApiTest` has 19 errors (missing UserRepository mock in a
   `@WebMvcTest`). Already fixed on develop 2558497 (passes in the merged build) - pulling develop fixes it.
5. **M1 frontend (suggestion):** dashboards have no link to `/reviews`, and the token is memory-only (reload = logged
   out). My `/reviews` pages have their own sign-in card that calls M1's `auth-service.login` + `useAuth().login`,
   so the demo works anyway. Nice to have in M1's dashboards: `<Link href="/reviews">Reviews</Link>`.
6. **Your local Postgres `lms` database:** if it still has the old assessment V5_1/V5_2/V5_3 rows in
   `flyway_schema_history`, Flyway refuses my V5_1. Drop/recreate it (or use a new DB_URL), then load
   `DOCS/m5-demo/m5-demo-seed.sql`. Not run by me (no password) - the seed itself is verified on H2.
7. Postgres tests: run `powershell -ExecutionPolicy Bypass -File DOCS\scripts\m5-run-check.ps1 -WithPostgresTests`
   in your PowerShell (hidden password prompt) for the Postgres schema + flow tests and a dev-profile start.

Remember: press **F5 (Refresh)** on the `lms` project in Eclipse after applying the patches.

## Decisions I made (no questions asked, per your instruction)
- `GET /api/v1/reviews/eligible` **replaces** `/api/v1/reviews/me/enrolments` (one endpoint, extended with trainer
  name, enrolment status and `canReview`; ACTIVE enrolments are listed so the page can grey them out).
- Real-mode sign-in lives on the review pages (M1's API + context), because M1 redirects to dashboards that have
  no link to reviews and the token does not survive a reload.
- View-as toggle + "Demo data" banner + "Reset demo data" exist **only** when `NEXT_PUBLIC_USE_MOCKS=true`.
  Mock data = the same people/courses as the SQL seed; state in sessionStorage (try/catch).
- Review screens render on the server but stay hidden + `inert` until hydration (a Cypress run showed clicks
  could be lost before hydration); this also keeps Next 16's instant-navigation validation clean.
- Demo password `ReviewDemo2026!` (BCrypt 12 hash in the seed, same encoder as M1). Seed ids 9001-9299 so it
  never collides with real data and can be re-run.

## How to apply the queue
Each patch is one commit, in order, from the repo root in PowerShell:
```powershell
git apply --cached ".git/m5-queue-reviews/NN-name.patch"
git commit -m "<message below>"
```
Your working tree already has the final state; after the last patch `git status` shows only CLAUDE.md-excluded
files. Do **not** stage `frontend/package-lock.json` (untouched by me).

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
| 10 | 10-red-B5-eligible-enrolments.patch | red | `M5 test(red): GET /reviews/eligible - learner enrolments with course, trainer and review state` |
| 11 | 11-green-B5-eligible-enrolments.patch | green | `M5 feat(green): GET /reviews/eligible in one call (replaces /reviews/me/enrolments)` |
| 12 | 12-red-F1-review-frontend-and-e2e.patch | red | `M5 test(red): review frontend Jest suites + Cypress E2E (real backend flow and mock flow)` |
| 13 | 13-green-F1-review-frontend.patch | green | `M5 feat(green): review pages (learner home, write/edit, course page, moderation, trainer), M1 sign-in, mock View-as` |
| 14 | 14-docs-demo-seed-guide.patch | docs | `M5 docs: demo guide, demo seed SQL (BCrypt logins), H2 demo backend script` |
| 15 | 15-test-merge-safe-course-table.patch | test | `M5 test: course test table works with M2's Course entity (is_active added if missing)` |
| 16 | 16-docs-final-results.patch | docs | `M5 docs: final results, Needs Bhavik, integration notes for develop 2558497, demo seed uses M2 status` |

Patch 15 has no red/green pair: it only makes my existing H2 test setup compatible with M2's entity
(found by building my work merged with develop 2558497).

## Not done yet (your "LATER" list)
Postman collection (DOCS/postman/M5-Reviews), DOCS/M5-REQUIREMENTS.md (FR-IDs), DOCS/M5-DIAGRAMS.md.
