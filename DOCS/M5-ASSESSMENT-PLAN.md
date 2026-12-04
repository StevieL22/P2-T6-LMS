# M5 - Assessment Management: Plan

**Owner:** Bhavik Panchal (branch `feature-m5`) · **Status:** In progress · **Date:** 2026-12-03

Assessment Management = quizzes, questions, attempts/submissions and grading. It builds on the
tables that already exist in this branch's `V1__initial_schema.sql`. The API shape is based on the
assessment design in `backend/docs/M4-enrolment-assessment-design.md` (feature-m4).

---

## 1. Decisions

| # | Decision |
|---|---|
| D1 | The module is self-contained on `feature-m5`. It works end to end without waiting for other modules. |
| D2 | This branch's V1 tables are the source of truth. Missing columns go in `V5_1__assessment_status_and_soft_delete.sql` (runs after the existing Reviews V5). |
| D3 | Data from outside the module (current user, course owner, enrolment) is read through small interfaces with my own simple implementations (section 6). |
| D4 | The existing Reviews code on this branch is left untouched. |
| D5 | Question types: `SINGLE_CHOICE` and `TRUE_FALSE`, exactly one correct option. Attempts are always limited (V1 requires `max_attempts > 0`). No time limits. |
| D6 | An enrolment counts as active when `monolith.enrollment.status = 'ACTIVE'`. |

---

## 2. Tables (already in V1, `monolith` schema)

| Table | Key columns | Used for |
|---|---|---|
| `assessment` | course_id FK, title, passing_score (0-100), max_attempts (> 0) | A quiz belonging to a course |
| `question` | assessment_id FK, prompt, points (> 0), position (unique per assessment) | Questions in order |
| `question_option` | question_id FK, option_text, is_correct, position (unique per question) | Answer choices |
| `attempt` | assessment_id FK, user_id FK, score (0-100), status, submitted_at | One submission by a learner |
| `attempt_answer` | attempt_id FK, question_id FK, selected_option_id, UNIQUE(attempt_id, question_id) | The learner's chosen option per question |

Good things V1 already gives us: the composite FK `(question_id, selected_option_id) -> question_option`
means the database rejects an answer whose option belongs to a different question.

---

## 3. Migration: `V5_1__assessment_status_and_soft_delete.sql`

V1 is missing status, soft delete, audit columns and attempt details. The migration only **adds**
columns (it never drops or renames), so it does not break anyone else's work.

```sql
-- assessment: lifecycle, soft delete, audit
ALTER TABLE monolith.assessment
    ADD COLUMN description  varchar(2000),
    ADD COLUMN status       varchar(20) NOT NULL DEFAULT 'DRAFT',
    ADD COLUMN is_active    boolean     NOT NULL DEFAULT true,
    ADD COLUMN published_at timestamptz,
    ADD COLUMN created_by   bigint REFERENCES monolith."user"(user_id),
    ADD COLUMN updated_by   bigint REFERENCES monolith."user"(user_id),
    ADD CONSTRAINT assessment_status_check CHECK (status IN ('DRAFT','PUBLISHED','ARCHIVED'));

-- question: type
ALTER TABLE monolith.question
    ADD COLUMN question_type varchar(20) NOT NULL DEFAULT 'SINGLE_CHOICE',
    ADD CONSTRAINT question_type_check CHECK (question_type IN ('SINGLE_CHOICE','TRUE_FALSE'));

-- attempt: attempt number, points, pass/fail
ALTER TABLE monolith.attempt
    ADD COLUMN attempt_number bigint NOT NULL,
    ADD COLUMN earned_points  bigint NOT NULL,
    ADD COLUMN total_points   bigint NOT NULL,
    ADD COLUMN passed         boolean NOT NULL,
    ADD CONSTRAINT attempt_number_unique UNIQUE (assessment_id, user_id, attempt_number),
    ADD CONSTRAINT attempt_points_check CHECK (earned_points BETWEEN 0 AND total_points),
    ADD CONSTRAINT attempt_status_check CHECK (status IN ('SUBMITTED'));

-- attempt_answer: grading result per question (keeps history readable)
ALTER TABLE monolith.attempt_answer
    ADD COLUMN is_correct     boolean NOT NULL,
    ADD COLUMN points_awarded bigint  NOT NULL CHECK (points_awarded >= 0);

-- Lookups used by the API
CREATE INDEX idx_assessment_course ON monolith.assessment (course_id, is_active);
CREATE INDEX idx_attempt_assessment_user ON monolith.attempt (assessment_id, user_id);
```

All numbers in this schema are `bigint`, so every number in the Java entities is a `Long`
(Hibernate's `validate` mode refuses an `Integer` field mapped to a `bigint` column).

**Why the `UNIQUE (assessment_id, user_id, attempt_number)`?** If a learner double-clicks "Submit",
two requests could both think they are attempt #1. The database refuses the second one, so the
max-attempts rule cannot be bypassed by a race condition.

---

## 4. Business rules

| ID | Rule | Where it is checked | Error |
|---|---|---|---|
| R1 | Only the course's trainer (`course.trainer_id`) or an ADMIN can create, edit, publish, archive or delete an assessment. | Service | 403 `NOT_COURSE_OWNER` |
| R2 | Each question has 2-6 options and **exactly one** correct option. TRUE_FALSE has exactly 2. | Service (+ `@Valid` for sizes) | 400 `INVALID_QUESTION` |
| R3 | An assessment needs at least 1 question to be published. Status flow: DRAFT -> PUBLISHED -> ARCHIVED only. | Service | 409 `INVALID_STATUS_TRANSITION` |
| R4 | Questions and options can only be changed while the assessment is DRAFT (so old attempts always match their questions). | Service | 409 `ASSESSMENT_NOT_EDITABLE` |
| R5 | Only a LEARNER with an ACTIVE enrolment in the course can submit an attempt, and only on a PUBLISHED, active assessment. | Service (enrolment gateway) | 403 `NOT_ENROLLED`, 409 `ASSESSMENT_NOT_PUBLISHED` |
| R6 | A learner cannot submit more than `max_attempts` attempts. | Service + DB unique key | 409 `MAX_ATTEMPTS_REACHED` |
| R7 | Every answer must point to a question of this assessment and an option of that question; no question answered twice. Unanswered questions score 0. | Service + DB FKs | 400 `INVALID_ANSWER` |
| R8 | `score = round(earned_points * 100 / total_points)`; `passed = earned_points * 100 >= passing_score * total_points` (exact integer comparison, so 69.9% never rounds up to a pass of 70). | Service | - |
| R9 | Learners never see `is_correct` before submitting. After submitting they see which of their answers were right. | DTO mapping | - |
| R10 | Attempts are never deleted. Deleting an assessment is a soft delete (`is_active = false`) and hides it from lists. | Service | - |
| R11 | A learner can only read their own attempts; the course trainer and ADMIN can read all attempts of the course's assessments. | Service | 403 |
| R12 | Unknown, soft-deleted, or (for learners) DRAFT assessments return 404, so learners can't discover unpublished quizzes. | Service | 404 `ASSESSMENT_NOT_FOUND` |

---

## 5. Endpoints (all under `/api/v1`, all need a JWT)

Endpoints #1-#7 follow the assessment design doc; #8-#11 are what the quiz builder and trainer views need.

| # | FR-ID | Method + path | Who | Success | Main errors |
|---|---|---|---|---|---|
| 1 | FR-M5-01 | `POST /courses/{courseId}/assessments` (with questions) | Course TRAINER, ADMIN | 201 | 400, 401, 403, 404 |
| 2 | FR-M5-02 | `PATCH /assessments/{id}/publish` | Course TRAINER, ADMIN | 200 | 403, 404, 409 |
| 3 | FR-M5-03 | `GET /courses/{courseId}/assessments` | Enrolled LEARNER (published only), course TRAINER, ADMIN | 200 | 401, 403 |
| 4 | FR-M5-04 | `GET /assessments/{id}` (no correct answers for learners) | Enrolled LEARNER, course TRAINER, ADMIN | 200 | 403, 404 |
| 5 | FR-M5-05 | `POST /assessments/{id}/attempts` (submit + grade) | Enrolled LEARNER | 201 | 400, 403, 404, 409 |
| 6 | FR-M5-06 | `GET /assessments/{id}/attempts/me` | LEARNER | 200 | 403, 404 |
| 7 | FR-M5-07 | `GET /attempts/{id}` | Owner LEARNER, course TRAINER, ADMIN | 200 | 403, 404 |
| 8 | FR-M5-08 | `PUT /assessments/{id}` (replace title, settings, questions while DRAFT) | Course TRAINER, ADMIN | 200 | 400, 403, 404, 409 |
| 9 | FR-M5-09 | `PATCH /assessments/{id}/archive` | Course TRAINER, ADMIN | 200 | 403, 404, 409 |
| 10 | FR-M5-10 | `DELETE /assessments/{id}` (soft delete) | Course TRAINER, ADMIN | 204 | 403, 404 |
| 11 | FR-M5-11 | `GET /assessments/{id}/attempts` (all learners' attempts, paged) | Course TRAINER, ADMIN | 200 | 403, 404 |

- **401** = no token or bad token (handled by Spring Security's JWT filter). **403** = valid token but wrong
  role, not the course owner, or not enrolled.
- Errors use the shared shape: `timestamp, status, code, message, path, fieldErrors, traceId`.
- Request/response bodies: the design doc's examples (its section 4), renamed to match the V1
  columns (`passingScore` instead of `passMarkPercent`; no `timeLimitMinutes`). `score` is the
  0-100 percentage; `earnedPoints/totalPoints` are also returned.

---

## 6. Data from outside the module

My services depend on **small interfaces (gateways)** that live in my module. Each has a simple
implementation of my own (a plain SQL query on the V1 table, or the JWT), so the feature works end
to end. If a fuller implementation appears later, only the implementation class changes; the
services and their tests stay the same. (Same pattern as the Reviews `EnrollmentGateway`.)

| Need | Interface (in `assessment.application.service`) | My implementation |
|---|---|---|
| Who is calling, and their role (ADMIN / TRAINER / LEARNER) | `CurrentUserProvider.get() -> CurrentUser(userId, role)` | Reads the user id and role from the JWT |
| Does the course exist, and who is its trainer? | `CourseGateway.findCourse(courseId) -> Optional<CourseSummary(id, trainerId, name)>` | SQL on `monolith.course` |
| Is this learner actively enrolled in the course? | `EnrollmentGateway.isActivelyEnrolled(userId, courseId) -> boolean` | SQL on `monolith.enrollment` (`status = 'ACTIVE'`) |

## 7. Read-only queries the module offers

`AssessmentQueryService.hasPassed(userId, assessmentId)` and `statsForCourse(courseId)` (attempts,
average score, pass rate), for progress and reporting screens.

---

## 8. Code layout

```
backend/src/main/java/com/revature/lms/assessment/
  application/dto       CreateAssessmentRequest, QuestionRequest, OptionRequest, SubmitAttemptRequest,
                        AssessmentResponse, AttemptResultResponse, AssessmentSummaryResponse
  application/service   AssessmentService, AttemptService, GradingCalculator,
                        CourseGateway, EnrollmentGateway, AssessmentQueryService
  domain/entity         Assessment, Question, QuestionOption, Attempt, AttemptAnswer
  domain/enums          AssessmentStatus, QuestionType, AttemptStatus
  exception             AssessmentNotFoundException, MaxAttemptsReachedException, ...
  presentation          AssessmentController, AttemptController
  repository            JPA repositories + JdbcCourseGateway, JdbcEnrollmentGateway
```

Frontend (`frontend/src/app`, Atomic Design, mock mode):
trainer quiz builder `/courses/[courseId]/assessments/new`, learner quiz page `/assessments/[id]`,
result page `/attempts/[id]`. Atoms: OptionRadio, ScoreBadge. Molecules: QuestionCard, QuestionEditor.
Organisms: QuizForm, QuizBuilder, AttemptResult, AttemptHistoryTable.

---

## 9. Testing plan (Testing = 15 marks, Security = 15 marks)

| Level | What | Tool |
|---|---|---|
| Unit | GradingCalculator (rounding, pass boundary), AssessmentService, AttemptService: every rule R1-R12. Tests written first, committed separately (TDD evidence). | JUnit 5 + Mockito |
| Repository | Entities match tables, unique attempt number, composite option FK | `@DataJpaTest` |
| Controller | 201/400/401/403/404/409 for each endpoint, learner never gets `correct` | MockMvc + Spring Security test |
| Integration | Trainer creates + publishes, enrolled learner submits, result is graded | `@SpringBootTest` |
| E2E | Learner takes a quiz and sees the result | Cypress |
| API | All 11 endpoints with JWT, positive + negative cases | Postman collection |
| Frontend | Components and pages, mock services | Jest + Testing Library (>= 70%) |

Coverage targets: backend >= 80% lines, service >= 85% (JaCoCo).
Seed data (dev only): 10 assessments, 50 questions, 30 attempts.

## 10. Order of work

1. Migration + entities + repositories (repository tests first).
2. AssessmentService: create, edit draft, publish, archive, delete (tests first, separate commit).
3. AttemptService + GradingCalculator: submit, grade, max attempts, passed (tests first).
4. Controllers + MockMvc tests + Swagger annotations.
5. `@SpringBootTest` integration test.
6. Frontend pages + Jest tests.
7. Cypress E2E, Postman collection, FR-ID table with acceptance criteria, PlantUML sequence
   diagram "learner submits an attempt".

## 11. CODING questions (added Dec 4, migration `V5_3__coding_questions.sql`)

- Trainer: question type `CODING` with language (Java), optional starter code, and 1-20 test cases
  (stdin input -> expected stdout). Each test case is **sample** (shown to learners) or **hidden**
  (never sent to learners - like correct options). At least one sample is required.
- Learner: writes code, can **Run samples** (`POST /attempts/{attemptId}/questions/{questionId}/run`,
  nothing saved) while the attempt is open. On submit the server runs **all** test cases:
  points = question points * passed / total, rounded down; "Correct" only if every test passed.
  Results show the learner's own code and "passed X of Y" - never hidden inputs/outputs.
- Output comparison ignores line endings, trailing spaces and trailing blank lines only.
- Runner (`assessment/coding/ProcessJavaCodeRunner`): compile once with `javac`, then one **separate
  `java` process per test case**, started directly (no shell); environment cleared (no
  `POSTGRES_PASSWORD`, `JWT_SECRET_BASE64`, ...); ~5 s timeout per run (process killed); `-Xmx128m`;
  64 KB output limit; at most 2 runs at once (else 503 `CODE_RUNNER_BUSY`); temp folder deleted after.
- Switched on **only** in the dev profile: `assessment.coding.enabled=true` comes from
  `resources/assessment/coding-dev.properties`, loaded by `AssessmentCodingDevConfig` (`@Profile("dev")`).
  Everywhere else creating/running coding questions is refused (400 `INVALID_QUESTION` / 503 `CODING_DISABLED`).

## 12. Known limitations

- **Code runs without a container sandbox.** Learner code runs as the server's OS user in a separate
  JVM with a timeout, heap limit, output limit and an empty environment, but it can still read files
  the server user can read and open network connections. That is why coding is enabled only in the
  dev profile. Before any shared/production use, replace `ProcessJavaCodeRunner` with a real sandbox
  (e.g. a locked-down container per run) behind the same `CodeRunner` interface.
- Code is run inside the submit request (and its database transaction); a quiz with many coding
  questions makes submit take several seconds.
