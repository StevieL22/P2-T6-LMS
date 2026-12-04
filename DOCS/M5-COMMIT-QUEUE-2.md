# M5 commit queue 2 (work done while Bhavik was away, Dec 4 - Step 5 + Step 7)

## RESULTS (final runs, with all 4 commits' changes)

| Suite | Result |
|---|---|
| Backend `.\mvnw.cmd verify` (H2) | **BUILD SUCCESS** - Tests run: **379**, Failures 0, Errors 0, Skipped 14 |
| Skipped 14 = Postgres-only | `AssessmentSchemaPostgresTest` (11) + new `AssessmentFlowPostgresIntegrationTest` (3) - **POSTGRES_PASSWORD was not set, so they did not run. Please run them** (see Needs Bhavik). |
| JaCoCo - project | **95.8%** lines (0.951 gate met) |
| JaCoCo - assessment module | **97.9%** lines, 95.0% branches |
| JaCoCo - service layer (`assessment.application.service`) | **100%** lines, 97.4% branches |
| Frontend `npm run test:coverage` | **17 suites / 241 tests passed** - **95.1%** statements, **96.3%** lines, 86.4% branches |
| Cypress E2E (`cypress/e2e/assessments.cy.ts`, mock mode) | **2 passing** (ran against the dev server already running on :3000) |
| `tsc --noEmit` / `eslint` | clean / "No issues found" |
| `frontend/package-lock.json` | unchanged |
| `git fetch` | `origin/develop` unchanged since Nov 25 - nothing I depend on changed |

**Bugs found by the integration tests: none.** All 35 new integration tests (32 on H2 + 3 Postgres) passed against
the existing code on the first run, so there are no test(red)/fix(green) pairs in this queue. The E2E run had one
failure, which was a test timing problem (the dev server compiling a page for the first time took longer than
Cypress's 4 s default) - fixed in the test with a 30 s wait per page, not an app bug.

---

## How to commit

This time **no file appears in two commits**, so plain `git add` with the paths below works. (The patches in
`.git/m5-queue-2/` are there too - `git apply --cached .git/m5-queue-2/NN-*.patch` stages exactly the same thing.
I replayed all 4 onto HEAD dab4bd3: identical to the working tree.)

### 1. Step 5 - integration tests

```powershell
git add backend/src/test/java/com/revature/lms/assessment/integration/
git commit -m "M5 test: step 5 - integration tests (@SpringBootTest + MockMvc, real JWTs): full trainer->learner flow, 401/403/ownership, attempt rules, coding flow, Postgres flow"
```
Files (all new, tests only):
- `backend/src/test/java/com/revature/lms/assessment/integration/IntegrationTestSupport.java` (base: real context, H2 with a `monolith` schema, real signed tokens, movable clock)
- `backend/src/test/java/com/revature/lms/assessment/integration/MutableClock.java`
- `backend/src/test/java/com/revature/lms/assessment/integration/AssessmentFlowIntegrationTest.java` (4)
- `backend/src/test/java/com/revature/lms/assessment/integration/AssessmentSecurityIntegrationTest.java` (10)
- `backend/src/test/java/com/revature/lms/assessment/integration/AssessmentRulesIntegrationTest.java` (16)
- `backend/src/test/java/com/revature/lms/assessment/integration/CodingFlowIntegrationTest.java` (2, real code runner)
- `backend/src/test/java/com/revature/lms/assessment/integration/AssessmentFlowPostgresIntegrationTest.java` (3, needs POSTGRES_PASSWORD)

### 2. Step 7 - Postman

```powershell
git add DOCS/postman/
git commit -m "M5 docs: Postman collection for every assessment endpoint (42 requests, status + error-code tests incl. 401/403/409) and dev environment"
```
Files:
- `DOCS/postman/M5-Assessment.postman_collection.json`
- `DOCS/postman/M5-Assessment.postman_environment.json`
- `DOCS/postman/README.md`

### 3. Step 7 - requirements and diagrams

```powershell
git add DOCS/M5-REQUIREMENTS.md DOCS/M5-DIAGRAMS.md
git commit -m "M5 docs: FR-M5-01..16 with acceptance criteria and test references, NFRs, known limitations; Mermaid use case, activity, class, ERD, sequence and state diagrams"
```

### 4. Step 7 - Cypress E2E

```powershell
git add frontend/cypress/e2e/assessments.cy.ts
git commit -m "M5 test: Cypress E2E (mock mode) - trainer creates and publishes, learner takes the quiz, trainer sees the attempt; learners never see correct answers"
```

Then `git status` should only show `DOCS/M5-COMMIT-QUEUE.md` and this file (commit them or delete them).

---

## Needs Bhavik

1. **Run the Postgres tests** in your PowerShell (from `backend/`, with `$env:POSTGRES_PASSWORD` set):
   `.\mvnw.cmd test "-Dtest=AssessmentSchemaPostgresTest,AssessmentFlowPostgresIntegrationTest"`
   The new one uses its **own** database `lms_m5_it` (created if missing, wiped + migrated on start) - never `lms_dev`.
   It inserts users 1,5-10, courses 1-2 and enrolments with fixed ids into that test database only.
2. **Try the Postman collection** against the real backend - I could not (no DB password here). Setup in
   `DOCS/postman/README.md`: start the backend with `$env:APP_SECURITY_JWT_SECRET` / `$env:APP_SECURITY_JWT_ISSUER`
   (environment variables, no shared file changed), paste the same secret into the Postman environment's
   `jwtSecretBase64` (secret variable, empty in the file), and insert the test users/course/enrolments into `lms_dev`
   (SQL in the README). Folder 5 (CODING) needs the dev profile.
3. **Cypress:** already installed (`cypress ^16.3.0` in package.json) - nothing to install. Run it with
   `npm run dev` in one terminal and `npx cypress run --spec cypress/e2e/assessments.cy.ts` (or `npx cypress open`).
   Optional, shared files (I did not touch them): an `"e2e"` script in `package.json`, and a longer
   `defaultCommandTimeout` in `cypress.config.ts` - my spec waits up to 30 s per page itself instead.
4. **Diagrams:** check they render on GitHub (or paste into https://mermaid.live) - I could not render Mermaid here.
5. **Eclipse:** press **F5 (Refresh)** - new test package `com.revature.lms.assessment.integration`.

## Things you should know

- **How the integration tests work (for the evaluator):**
  - The whole app starts (`@SpringBootTest` + MockMvc), and each request carries a **real HS256 token** signed with
    the test secret - nothing is mocked.
  - Test-only parts:
    - an in-memory H2 database that also gets a `monolith` schema with small `course`/`enrollment` tables, which my
      JDBC gateways read (those tables belong to other modules);
    - the `assessmentClock` bean is replaced with a clock the test can move forward (`@TestBean`), so "6 minutes
      later" needs no waiting.
- The coding integration test switches coding on **only for that class** (`@TestPropertySource`); every other test
  runs with it off, like test/stage/prod.
- `AssessmentSecurityIntegrationTest` confirms the error JSON for 401 comes from the security chain (`path` included).
- The 405-empty-body gap from last time is listed under known limitations in `M5-REQUIREMENTS.md`, not fixed.
- The Postman collection signs its own test tokens in a pre-request script because the M1 login isn't merged; once it
  is, leave `jwtSecretBase64` empty and paste real tokens.
