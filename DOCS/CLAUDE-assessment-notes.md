# Archived: Assessment Management notes (from CLAUDE.md, Dec 4 2026)

> M5 was reassigned to Reviews & Learner Feedback. The Assessment code lives on branch
> `feature-m5-assessment` (local + origin, tip 162a216) - never touch that branch.
> These are the Claude Code project notes exactly as they were at the moment of the switch.
> Commands/paths below refer to that branch, not to feature-m5.

---

# Project memory for Claude Code (Bhavik's local file, not committed)

## Who I am and what I own
- I'm Bhavik Panchal (GitHub: Bhavik92204), in Revature's developer training program.
- Project 2 (P2): a Learning Management System. Repo: StevieL22/P2-T6-LMS; this folder is my clone.
- I build **Assessment Management** - quizzes, questions, attempts/submissions, grading.
  I work ONLY on branch `feature-m5`.

## Approach: this is MY project only
- Treat Assessment Management as my own project. Don't plan around teammates, don't wait
  for anyone, don't write questions for the team, and don't ask me to message them.
- Build on what's on feature-m5/develop.
- Anything from other modules (current logged-in user, courses, enrolment) is read through
  my own interfaces (gateways) with my own implementations, like `JdbcEnrollmentGateway` in
  the review package, so the feature works end to end on its own.

## Module ownership
- Stephen (M4) switched to Content Management. Assessment Management is mine.
- The database is the V1 migration in the repo (assessment, question, question_option,
  attempt, attempt_answer). My V5_x migrations only ADD to it.
- Do NOT use or change Stephen's V4 tables. His design doc
  (origin/feature-m4: backend/docs/M4-enrolment-assessment-design.md) is only a guide.
- Ignore older schema dumps (e.g. monolith_schema.sql) and other branches' V1 copies;
  this repo's V1 is the source of truth.

## Git rules (strict)
- Never commit, push, merge, rebase or reset. I do all of that.
- Never run `git pull`. I pull develop myself in PowerShell. When I say "I pulled develop",
  re-read the files and tell me what changed that affects me.
- `git fetch` is fine any time. Read other branches with `git log/diff/show origin/<branch>`,
  never by switching branches. Other read-only git (status, diff, ls-tree) is fine.
- When a task is done, stop and give me: files changed, a suggested commit message,
  and the exact `git add` command for only those files.
- Never stage frontend/package-lock.json changes caused by npm install
  (run `git restore frontend/package-lock.json`).
- TDD every time: tests first -> show they fail -> stop for my commit -> code ->
  tests pass -> stop for my commit.

## Merge-safe rules
- Code only in `com.revature.lms.assessment` (backend) and assessment-specific frontend files.
- My migrations are V5_x only. Never edit V1 or other members' migrations.
- Do not edit shared files (pom.xml, application*.yml, SecurityConfig, api.ts, layout,
  navbar) without asking me first.
- Before each step run `git fetch` and tell me if develop or other branches touched
  anything I depend on.
- Leave the old review package and review frontend untouched.

## Environment (Windows 11, PowerShell)
- Code: C:\Users\bhavi\Projects\P2-T6-LMS (backend = backend\, imported in Eclipse as Maven project `lms`).
- IDE: **Eclipse / STS is required by the trainer.** Claude Code runs beside it.
  After you change files, remind me to press F5 (Refresh) in Eclipse.
- Eclipse to use: C:\Users\bhavi\Downloads\eclipse-java-2026-09-R-win32-x86_64\eclipse\eclipse.exe
  (only install that runs on Java 25). Lombok 1.18.48 installed into it on Dec 3 (javaagent line
  in eclipse.ini). Older 2022-06 / 2025-12 installs have no Lombok - don't use them.
- Java 25 (C:\Tools\jdk-25). No global `mvn`: use `.\mvnw.cmd` inside backend/.
- Node 22, npm. PostgreSQL 18 runs as Windows service postgresql-x64-18;
  psql is at "C:\Program Files\PostgreSQL\18\bin\psql.exe" (not on PATH).
- MongoDB and MySQL are NOT installed; their startup/health errors are harmless.

## How to run
- Backend (from backend/): set `$env:POSTGRES_PASSWORD` (ask me; never write it to a
  file), then `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"`.
  http://localhost:8080, Swagger at /swagger-ui.html.
- Backend tests: `.\mvnw.cmd verify` (JaCoCo report in backend/target/site/jacoco).
  Test profile = in-memory H2, Flyway OFF, tables built from entities (create-drop).
  The Postgres schema test (AssessmentSchemaPostgresTest) only runs when
  POSTGRES_PASSWORD is set; it uses its own database `lms_m5_test` (created, cleaned and
  migrated by the test - never lms_dev). I run it in my own PowerShell so the password
  never appears in the chat.
- Frontend (from frontend/): `npm run dev` (http://localhost:3000), `npm test`,
  `npm run test:coverage`.
- If migrations change, reset the local DB: drop and recreate database lms_dev with psql.

## Backend guidelines
- Java 25, Spring Boot 4.1.2, Spring Security + JWT, Data JPA, Flyway, springdoc,
  Lombok, JaCoCo, Maven (`.\mvnw.cmd`). Package root `com.revature.lms`.
- Dev DB: PostgreSQL `lms_dev`, schema `monolith`, Flyway migrations in
  src/main/resources/db/migration, `ddl-auto: validate` (entities must match tables exactly).
- My first migration: `V5_1__assessment_status_and_soft_delete.sql` (runs after the Reviews V5).
- All numeric columns are `bigint` -> Java `Long` (Hibernate validate rejects Integer vs bigint).
- Module-first layout like M1: `presentation` (controllers), `application/service`,
  `application/dto`, `domain/entity`, `domain/enums`, `repository`, `exception`.
  A mapper class is welcome.
- Controller -> Service -> Repository. Controllers thin, DTOs only (never entities) in the
  API, `@ControllerAdvice` for errors, `@Valid` on bodies, `@Transactional` in services,
  constructor injection, soft delete only, pagination where it makes sense.
- API names plural under /api/v1. Error JSON: timestamp, status, code, message,
  path, fieldErrors, traceId.

## Frontend conventions
- Next.js 16 App Router under `frontend/src/app`, TypeScript, Tailwind, axios
  (`@/services/api`), `@/` = src. Atomic Design required by the trainer:
  components/atoms, molecules, organisms, (templates), pages in app/.
- Jest tests in src/tests/, import `describe/expect/test` from "@jest/globals"
  plus "@testing-library/jest-dom/jest-globals" (Cypress types clash with global
  expect). In files that use jest.mock(), use the global `jest` (not imported)
  so the mock is hoisted.
- `NEXT_PUBLIC_USE_MOCKS=true` in .env.development switches services to mock data.

## Frontend scope (team decision)
- Only my module's frontend. No login page.
- Trainer view: list a course's assessments, create, add/edit questions and options
  (exactly one correct), publish, view attempts.
- Learner view: list PUBLISHED assessments, take one, submit, see score and pass/fail,
  see my attempt history. Never show correct answers.
- Dev-only "View as: Trainer | Learner" toggle with a mock userId, kept in ONE file
  (src/services/assessment-session.ts) so real auth can replace it later.
- All API calls go through src/services/assessment-service.ts using the shared axios from
  @/services/api. Types in src/types/assessment.ts, mocks in
  src/services/mocks/assessments.mock.ts (NEXT_PUBLIC_USE_MOCKS).
- Routes only under src/app/assessments/. Atomic Design.
- Endpoint paths must match my backend controllers exactly.

## Assessment Management (my module)
### V1 tables (monolith schema) I build on
- assessment(assessment_id, course_id FK, title, passing_score 0-100, max_attempts > 0, created_at, updated_at)
- question(question_id, assessment_id FK, prompt, points > 0, position > 0, UNIQUE(assessment_id, position))
- question_option(option_id, question_id FK, option_text, is_correct, position, UNIQUE(question_id, position))
- attempt(attempt_id, assessment_id FK, user_id FK, score 0-100, status, submitted_at)
- attempt_answer(answer_id, attempt_id FK, question_id FK, selected_option_id,
  FK (question_id, selected_option_id) -> question_option, UNIQUE(attempt_id, question_id))
### Added by V5_1
- assessment: description, status (DRAFT/PUBLISHED/ARCHIVED), is_active, published_at,
  created_by, updated_by. question: question_type (SINGLE_CHOICE/TRUE_FALSE).
  attempt: attempt_number (UNIQUE per assessment+user), earned_points, total_points, passed,
  status CHECK 'SUBMITTED'. attempt_answer: is_correct, points_awarded.
### API and rules (full list in DOCS/M5-ASSESSMENT-PLAN.md)
- Endpoints (all /api/v1, JWT): POST /courses/{courseId}/assessments; PATCH /assessments/{id}/publish;
  GET /courses/{courseId}/assessments; GET /assessments/{id} (learners never see correct answers);
  POST /assessments/{id}/attempts; GET /assessments/{id}/attempts/me; GET /attempts/{id}.
- Rules: exactly one correct option per question; only the course's trainer or an admin
  manages assessments; attempts only on PUBLISHED assessments by learners with an ACTIVE
  enrolment; max attempts enforced (409); score = earned/total points as a percentage;
  passed if earned*100 >= passing_score*total; attempts kept forever.

## Old Reviews work on feature-m5 (pushed Dec 1, not part of my module)
- V5__review_moderation_and_soft_delete.sql; backend .../review/ (26 unit tests);
  frontend review components + app/reviews/page.tsx (39 Jest tests); DOCS/M5-REVIEWS-README.md.
- Leave it untouched. Its patterns (gateway interface, mock-mode service, Atomic components) are
  worth reusing.

## Build order (one step at a time, TDD, stop for my commits)
Backend first, then frontend.
Status (Dec 3): plan committed (0fdb5fb), step 1 red tests committed (6bfe26e), step 1 green
committed + pushed (ab23388). Step 2 red tests written (AssessmentServiceTest 28 tests,
AssessmentJdbcGatewaysTest 6 tests); red committed. Step 2 green written (83 tests pass,
assessment 100% lines); waiting for my green commit.
Step 2 green committed (2bafee7), 2b red (e879edd), 2b green (d85169e), all pushed.
Step 3 red (d6373c0) + green committed and pushed; Postgres schema test passes (my PowerShell).
`verify` now PASSES project-wide (95.6% > 0.951). Step 4 red committed + pushed. Step 4 green
written: 261 tests pass, BUILD SUCCESS, assessment 98.7% lines, project 95.4%; waiting for my green
commit. Not yet tested (written in green without a test): AssessmentJwtDecoders misconfiguration
errors (bad Base64 / <32 bytes / no issuer) and exception-handler 405/415/401/403 branches.
Step 4 green committed + pushed. Step 5 (integration test) SKIPPED for now by my choice - come back
to it (@SpringBootTest, real H2 + real tokens; check EXPIRED survives rollback + start's flush order).
Step 6 (frontend) red committed + pushed. Step 6 green written Dec 4: all 14 Jest suites /
187 tests pass, frontend coverage 95.7% statements / 97% lines, tsc and eslint clean;
waiting for my green commit. Next: step 5 (integration test, skipped earlier) or step 7.
Step 6 green committed (85ee7e4). Fix Dec 4: every assessments page that calls useParams() is split
into <XContent/> wrapped in <Suspense fallback={LoadingIndicator}> ("Stream" fix for Next 16
"Blocking Route" errors; next.config untouched, no `instant = false`).
Suspense fix committed (6f7a893). Learner fixes (Dec 4): red committed; green written (15 suites / 211 tests, 95.9% stmts / 97% lines),
waiting for my green commit. New: molecules/NextAttemptAction; AttemptHistory exports AttemptHistoryTable
(AssessmentDetail loads myAttempts once for learners and passes them in). Design:
helper services/attempt-availability.ts attemptAvailability(quiz, myAttempts, now) -> {used, max,
remaining, usedText "X of Y attempts used", action start | resume(attemptId) | blocked(reason, message)}.
Order = backend start(): open IN_PROGRESS within deadline+30s -> Resume (even if CLOSED); not
accepting -> CLOSED "This quiz is closed." / PAST_DUE "The due date has passed." / NOT_OPEN
"This quiz is not accepting attempts."; used >= max -> "No attempts left". Detail page: Start quiz /
Resume quiz / message + count. Results page (own learner result only): "Reattempt" link to /take only
when action = start, plus count; trainers see neither.
Dec 4 (away session): Tasks A (resume bug), B (M1 restyle), C (CODING questions) done; 8 commits queued as
patches in .git/m5-queue/ (apply with `git apply --cached`), list + results in DOCS/M5-COMMIT-QUEUE.md.
Backend verify BUILD SUCCESS 344 tests (Postgres test skipped - run it), project 95.4%; frontend 241 tests 96.3% lines.
CODING design: V5_3 (question.language/starter_code, question_test_case, attempt_answer code_answer/tests_passed/
tests_total, option XOR code); coding/ProcessJavaCodeRunner (javac once, java per test case, no shell, empty env,
5 s, -Xmx128m, 64 KB, 2 at once); enabled only by @Profile("dev") AssessmentCodingDevConfig +
resources/assessment/coding-dev.properties; POST /attempts/{id}/questions/{qid}/run (LEARNER); points =
points*passed/total rounded down. Known gap: 405 returns empty body (controller-scoped advice).
Queue 1 committed (up to dab4bd3). Dec 4 (2nd away session): Step 5 integration tests (package
assessment/integration: IntegrationTestSupport = @SpringBootTest+MockMvc, real JWTs, H2 with monolith.course/
enrollment test tables, @TestBean MutableClock "assessmentClock"; Postgres flow test uses DB lms_m5_it) + Step 7
(DOCS/postman, DOCS/M5-REQUIREMENTS.md, DOCS/M5-DIAGRAMS.md, frontend/cypress/e2e/assessments.cy.ts - Cypress is
installed). No bugs found. 4 commits in DOCS/M5-COMMIT-QUEUE-2.md. Backend 379 tests, project 95.8%, services 100%.
Frontend notes: CountdownTimer rounds seconds UP; helper services/assessment-routes.ts (parseId,
datetime-local conversion); one harmless act() warning from the "shows loading first" test.
Step 6 design:
- api.ts has NO auth header -> assessment-service passes { headers: authHeaders() } on every call
  (api.ts untouched). No new npm packages.
- Routes: /assessments, /assessments/course/[courseId]/new, /assessments/[assessmentId],
  .../edit, .../take, .../attempts, .../results/[attemptId]. Pages are thin "use client" wrappers
  using useParams()/useRouter() (Next 16: server params are a Promise); logic lives in organisms.
- Session file: DEV_USERS trainer 5 / learner 7, DEV_COURSES 1-3, localStorage "assessment.viewAs",
  dev token setAuthToken(); useCurrentUser via useSyncExternalStore.
- Mock seed: course 1 (trainer 5): 101 Java Basics PUBLISHED 15min/3 attempts, 102 OOP DRAFT,
  103 Collections CLOSED (learner 7: 50% failed), 104 Old Syntax ARCHIVED, 105 Exceptions PUBLISHED
  max 1 (used, 100%). 101 has 2 attempts by learner 8. Course 2 (trainer 5): 201 REST Basics no limit.
  Course 3 (trainer 6): 301; learner 7 enrolled in 1,2 only. Mock functions take (user, ...) like services.
- toApiError() normalises axios/mock/network errors to ApiError; ErrorAlert shows message,
  fieldErrors, "Reference: traceId", Try again.
Step 4 decisions (security, my choice "option 1" + conditions):
- develop/feature-m5 have NO SecurityConfig/JWT. M1 (feature-m1, not merged) uses Spring
  oauth2ResourceServer + NimbusJwtDecoder HS256, Base64 secret `app.security.jwt.secret`
  (env JWT_SECRET_BASE64), issuer `app.security.jwt.issuer` (https://lms.revature.com),
  sub = userId, claim "role" = ADMIN/TRAINER/LEARNER; its LmsJwtAuthenticationConverter sets
  principal LmsUserPrincipal, credentials = Jwt, authority ROLE_<DB role>. OpenAPI scheme "bearerAuth".
- Mine: assessment/config/AssessmentSecurityConfig = own SecurityFilterChain, explicit @Order,
  securityMatcher only /api/v1/assessments/**, /api/v1/courses/*/assessments/**, /api/v1/attempts/**;
  stateless, CSRF off, same JWT properties; uses M1's JwtDecoder/converter if present; no secret
  configured -> app still starts, calls 401. No new pom dependencies. No bean may clash with M1's.
  Role rules in the chain (403 ACCESS_DENIED): manage = TRAINER/ADMIN, take/submit/me = LEARNER.
- assessment/security/JwtCurrentUserProvider: sub -> userId; ROLE_ authority beats "role" claim;
  Jwt found in principal (standard) or credentials (M1).
- Error JSON (401/403 from chain too): timestamp, status, code, message, path, fieldErrors, traceId
  (X-Trace-Id echoed). Codes: UNAUTHENTICATED, ACCESS_DENIED, VALIDATION_FAILED, MALFORMED_REQUEST,
  INVALID_PARAMETER, INTERNAL_ERROR (no details leaked) + the service codes.
- Endpoints: POST /assessments/{id}/attempts = start (201 + Location, 200 if resumed);
  POST /attempts/{id}/submit; PATCH .../settings|publish|close|reopen|archive; DELETE = 204;
  trainer attempt list paged ?page=0&size=20 (max 100) -> {content,page,size,totalElements,totalPages}.
  Learner JSON has no "correct" key at all (NON_NULL).
Shared rules live in application/service/AccessRules (requireCanManage, requireLearner).
Step 3 decisions:
- Grading (GradingCalculator, pure static): score = earned*100/total ROUNDED DOWN;
  passed = score >= passingScore. Rounding down keeps the shown score and pass/fail consistent
  (2/3 = 66, fails 67). This replaces the plan's "round" wording (fix DOCS in step 7).
- start(quizId, learner): learners only (403 LEARNERS_ONLY) -> quiz 404 -> enrolled 403 ->
  visible (else 404) -> open attempt: resume it if time left (resumed=true, no new attempt),
  or mark it EXPIRED if past deadline+grace -> acceptsNewAttempts else 409
  ASSESSMENT_NOT_ACCEPTING_ATTEMPTS -> count all attempts >= max -> 409 MAX_ATTEMPTS_REACHED ->
  saveAndFlush IN_PROGRESS (deadline = now + limit); DataIntegrityViolation -> 409 ATTEMPT_CONFLICT.
  Response includes the quiz WITHOUT correct answers.
- submit(attemptId, answers, learner): learners only -> 404 ATTEMPT_NOT_FOUND -> owner 403
  NOT_ATTEMPT_OWNER -> IN_PROGRESS else 409 ATTEMPT_NOT_IN_PROGRESS -> deadline + 30 s grace
  else mark EXPIRED + 409 ATTEMPT_TIME_EXPIRED (@Transactional(noRollbackFor) keeps EXPIRED) ->
  answers valid else 400 INVALID_ANSWER -> grade. Unanswered = 0 points; empty list allowed.
  Results show right/wrong per own answer, never which option was correct.
- myAttempts (learner, PUBLISHED/CLOSED), getAttempt (owner learner / course trainer / admin),
  attemptsForAssessment (trainer/admin, paged).
Clock bean: "assessmentClock" in assessment/config/AssessmentConfig, injected with
@Qualifier(AssessmentConfig.CLOCK) so it can't clash with another module's Clock.
Step 2b decisions (agreed):
- Lifecycle: DRAFT -publish-> PUBLISHED -close-> CLOSED -reopen-> PUBLISHED;
  PUBLISHED/CLOSED -archive-> ARCHIVED. Learners see PUBLISHED + CLOSED (CLOSED = results only).
  Reopen blocked (409) while dueAt is in the past. Publish blocked (409) if dueAt passed.
- Edit questions (PUT, full replace) only in DRAFT -> else 409 ASSESSMENT_NOT_EDITABLE.
  Replace = clearQuestions(); flush(); add new (avoids UNIQUE(assessment_id, position) clash).
- Settings (maxAttempts, timeLimitMinutes, dueAt) editable in DRAFT/PUBLISHED/CLOSED, not
  ARCHIVED; null clears limit/due date; dueAt must be in the future (400 INVALID_SETTINGS).
  Lowering maxAttempts never touches attempts.
- Soft delete in any status (is_active=false), attempts kept.
- dueAt passed = acts like CLOSED: Assessment.acceptsNewAttempts(now); responses have
  `acceptingAttempts`. Service + mapper take a java.time.Clock (fixed clock in tests).
- V5_2 migration: CLOSED in status check; assessment.time_limit_minutes (>0), due_at;
  attempt.started_at, deadline_at; earned/total/passed nullable for IN_PROGRESS;
  attempt status IN_PROGRESS/SUBMITTED/EXPIRED; SUBMITTED requires points; partial unique
  index = one IN_PROGRESS attempt per learner+quiz.
- Consequence for step 3: attempts become two-phase. POST .../attempts/start records
  started_at and deadline_at (= start + limit, frozen at start); submit is checked against
  deadline_at on the server.
Step 2 design: service methods take a `CurrentUser(userId, UserRole)` argument (the controller
gets it from the JWT in step 4); exceptions extend AssessmentException(status, code);
gateways CourseGateway + LearnerEnrollmentGateway (impls JdbcCourseGateway,
JdbcLearnerEnrollmentGateway - named so they don't clash with review's JdbcEnrollmentGateway bean).
Step 2 scope = create / publish / list / view. Edit draft, archive and soft delete come later.
Known issue: pom.xml (shared) has a JaCoCo BUNDLE rule of 0.951 line coverage, so
`.\mvnw.cmd verify` fails on the whole project (83.4%) because of OLD code (config,
review entity/gateway, LmsApplication) - it already failed before my module existed.
DECISION (Dec 3): option (c) - leave it. Do NOT touch pom.xml. "Done" for each step =
all tests pass (Failures 0, Errors 0) + my module's own coverage meets the aims
(lines 80%, services 85%), reported from the JaCoCo CSV. The project-wide 0.951 gate
failing is expected and not a blocker.
1. Migration V5_1 + entities + repositories
2. AssessmentService (create quiz with questions/options, publish, list, view without
   correct answers for learners)
3. AttemptService (submit, score, pass/fail, max attempts)
4. Controllers + MockMvc tests + Swagger
5. Integration test (trainer creates + publishes, learner submits)
6. Frontend: quiz builder, take-quiz page, results page (mock mode + Jest tests)
7. Cypress E2E, Postman collection, requirement IDs and a sequence diagram in DOCS/

## Definition of done (each step)
- Tests written first and committed by me (red), then code (green).
- All tests pass with `.\mvnw.cmd verify` (ignore only the project-wide JaCoCo 0.951 gate,
  see "Known issue"). Show me the results.
- Coverage aims: backend 80% lines, services 85%, frontend 70%.
- Endpoints show in Swagger with JWT. 401 vs 403 and ownership checks tested.
- Then stop and give me the files to git add and a commit message.

## Diagrams (later) - notes for my part of the team UML
- Assessment use cases (trainer: create/edit/publish/view attempts; learner: list/take/submit/history).
- Quiz-taking activity flow (open quiz -> answer -> submit -> graded -> pass/fail, retry if attempts left).
- Class diagram + ERD for the 5 assessment tables (incl. V5_1 columns).
- Sequence diagram: learner submits an attempt (controller -> AttemptService -> gateways ->
  repositories -> grading -> response).

## Grading (trainer's submission guidelines, 100 marks)
- Security 15 and Testing 15 are the biggest. Also architecture/UML 10, backend 10,
  frontend 10, database 10, requirements 10, coverage/quality 5, Swagger 5, demo 5.
- Required: unit + integration (MockMvc) + E2E (Cypress/Playwright) + API (Postman)
  tests; JaCoCo backend >= 80% lines, service >= 85%; frontend >= 70%; real Swagger
  endpoints with JWT; 401 vs 403 + ownership checks; TDD evidence in git history;
  FR-IDs with acceptance criteria and test references; UML diagrams + ERD; seed data
  (10 quizzes, 50 questions, 30 submissions suggested).

## How to help me
- One task at a time. Explain what you did simply enough that I can present it
  and answer evaluator questions. I'm learning; don't skip the "why".
- Ask before big or risky changes. Keep this file up to date when facts change.
