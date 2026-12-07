# M4 — Enrolment and assessment integration

**Status:** Implemented in the shared LMS backend.

**Tenant model:** Single-tenant; the existing schema has no team scope.

## Data model

M4 extends the baseline tables in the `monolith` schema rather than creating
parallel tables:

- `enrollment` remains the shared enrolment source used by M3 and M5. Its
  existing `(user_id, course_id)` uniqueness is preserved.
- `assessment`, `question`, `question_option`, `attempt`, and
  `attempt_answer` hold assessment content and results.
- Flyway `V7__m4_enrolment_assessment.sql` adds M4 status, scoring, audit,
  constraints, and indexes while backfilling compatible legacy rows.

All API paths are under `/api/v1` and require M1 JWT authentication. The
backend remains authoritative for role, ownership, and enrolment checks.

## API

| Method and path | Access | Behavior |
| --- | --- | --- |
| `POST /courses/{courseId}/enrolments` | LEARNER | Enrol the authenticated learner in an available course. |
| `GET /enrolments/me?page=&size=` | LEARNER | List the learner's enrolments. |
| `GET /enrolments/{id}` | Owning LEARNER, ADMIN | Read an enrolment. |
| `GET /courses/{courseId}/enrolments?page=&size=` | Owning TRAINER, ADMIN | List course enrolments. |
| `POST /courses/{courseId}/assessments` | Owning TRAINER, ADMIN | Create a draft assessment and questions. |
| `PATCH /assessments/{id}/publish` | Owning TRAINER, ADMIN | Publish a non-empty draft assessment. |
| `GET /courses/{courseId}/assessments` | Enrolled LEARNER, owning TRAINER, ADMIN | Learners see published assessments; managers see all. |
| `GET /assessments/{id}` | Enrolled LEARNER, owning TRAINER, ADMIN | Learners never receive correct-answer flags. |
| `POST /assessments/{id}/attempts` | Enrolled LEARNER | Submit and score an attempt. Unanswered questions score zero. |
| `GET /assessments/{id}/attempts/me` | LEARNER | Read the learner's attempt history. |
| `GET /attempts/{id}` | Owning LEARNER, owning TRAINER, ADMIN | Read an attempt result. |

Enrolment responses include the course title, description, and course status so
the learner's Courses page can display the actual M2 course information.
Assessment responses include per-question results; answer options are
nullable for unanswered questions.

## Cross-module behavior

- M1 supplies the authenticated user ID and role through `LmsUserPrincipal`.
- M2 supplies course existence, availability, trainer ownership, and course
  information. Trainers can only manage their own courses; ADMIN may manage
  any course.
- M3 progress changes are published as application events. An ACTIVE enrolment
  becomes COMPLETED when all active required lessons in active modules are
  completed. Assessment scores do not independently complete an enrolment.
- M5 continues to query `monolith.enrollment` using its existing user/course,
  status, and completion columns.
- M6 receives enrolment-created, course-completed, and graded-attempt events
  through the notification bridge.

## Operational notes

- Flyway V7 extends existing data in place; it does not drop tables or reset
  learner records.
- `maxAttempts = null` means unlimited attempts. Unanswered questions are
  persisted with a null selected option and receive zero points.
- A legacy published assessment with no questions cannot be attempted.
- PostgreSQL migration execution and live role journeys must be validated in
  the target development database before deployment.
