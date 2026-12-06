# M4 — Enrolment & Assessment: Data Model and API Contract

**Owner:** Member 4 · **Sign-off:** Member 1 (integration lead) · **Status:** Draft for S1 HD1 review

M4 adds 6 tables and 10 endpoints. Two of the endpoints are in the project baseline (marked **baseline**). The other 8 are M4 additions that need M1's sign-off.

---

## 1. ERD

```mermaid
erDiagram
    USERS ||--o{ ENROLMENT : "learner"
    COURSES ||--o{ ENROLMENT : "has"
    COURSES ||--o{ ASSESSMENT : "has"
    ASSESSMENT ||--|{ QUESTION : "contains"
    QUESTION ||--|{ ANSWER_OPTION : "offers"
    ASSESSMENT ||--o{ ATTEMPT : "taken as"
    ENROLMENT ||--o{ ATTEMPT : "allows"
    USERS ||--o{ ATTEMPT : "submits"
    ATTEMPT ||--|{ ATTEMPT_ANSWER : "records"
    QUESTION ||--o{ ATTEMPT_ANSWER : "answered in"
    ANSWER_OPTION ||--o{ ATTEMPT_ANSWER : "selected"

    ENROLMENT {
        bigint id PK
        bigint team_id
        bigint learner_id FK
        bigint course_id FK
        varchar status "ACTIVE | COMPLETED | CANCELLED"
        timestamp enrolled_at
        timestamp completed_at
    }
    ASSESSMENT {
        bigint id PK
        bigint team_id
        bigint course_id FK
        varchar title
        int pass_mark_percent
        int time_limit_minutes "null = none"
        int max_attempts "null = unlimited"
        varchar status "DRAFT | PUBLISHED | ARCHIVED"
    }
    QUESTION {
        bigint id PK
        bigint team_id
        bigint assessment_id FK
        text question_text
        varchar question_type "SINGLE_CHOICE | TRUE_FALSE"
        int points
        int display_order
    }
    ANSWER_OPTION {
        bigint id PK
        bigint team_id
        bigint question_id FK
        varchar option_text
        boolean is_correct
        int display_order
    }
    ATTEMPT {
        bigint id PK
        bigint team_id
        bigint assessment_id FK
        bigint enrolment_id FK
        bigint learner_id FK
        int attempt_number
        int score
        int max_score
        numeric score_percent
        boolean passed
        timestamp submitted_at
    }
    ATTEMPT_ANSWER {
        bigint id PK
        bigint team_id
        bigint attempt_id FK
        bigint question_id FK
        bigint selected_option_id FK
        boolean is_correct
        int points_awarded
    }
```

All tables also have `created_at`, `updated_at` and `created_by` (attempt_answer has `created_at` only).

## 2. Data rules enforced in the database

| Rule | Constraint |
| --- | --- |
| One enrolment per learner per course per team | `UNIQUE (team_id, learner_id, course_id)` on enrolment |
| A completed enrolment has a completion date | `CHECK (status <> 'COMPLETED' OR completed_at IS NOT NULL)` |
| Attempt numbers never repeat | `UNIQUE (team_id, assessment_id, learner_id, attempt_number)` on attempt |
| One answer per question per attempt | `UNIQUE (attempt_id, question_id)` on attempt_answer |
| Stable question and option order | `UNIQUE (assessment_id, display_order)`, `UNIQUE (question_id, display_order)` |
| Valid values | CHECKs on every status/type column, pass mark 0–100, score ≤ max_score |
| Attempts and results are kept | No cascade delete from enrolment or assessment to attempt |

Rules the **service** enforces (not the DB): course must be published (asks M2's CourseService), only LEARNER can enrol, exactly one correct option per question, attempt only on a PUBLISHED assessment by an ACTIVE enrolment, max attempts not exceeded.

## 3. Endpoints

All paths are under `/api/v1`. All require a JWT bearer token.

| # | Method + path | Purpose | Who | Success | Errors |
| --- | --- | --- | --- | --- | --- |
| 1 | `POST /courses/{courseId}/enrolments` **baseline** | Enrol current learner | LEARNER | 201 `EnrolmentResponse` | 404 course, 409 `ENROLMENT_DUPLICATE`, 409 `COURSE_NOT_PUBLISHED` |
| 2 | `GET /enrolments/me` | List my enrolments (paged) | LEARNER | 200 page of `EnrolmentResponse` | — |
| 3 | `GET /enrolments/{id}` | One enrolment | Owner LEARNER, ADMIN | 200 `EnrolmentResponse` | 403, 404 |
| 4 | `POST /courses/{courseId}/assessments` | Create assessment with questions | Course-owner TRAINER, ADMIN | 201 `AssessmentResponse` | 400 validation, 403, 404 |
| 5 | `PATCH /assessments/{id}/publish` | DRAFT → PUBLISHED | Course-owner TRAINER, ADMIN | 200 `AssessmentResponse` | 403, 404, 409 `INVALID_STATUS_TRANSITION` |
| 6 | `GET /courses/{courseId}/assessments` | List a course's assessments | Enrolled LEARNER (published only), owner TRAINER, ADMIN | 200 list | 403 `NOT_ENROLLED` |
| 7 | `GET /assessments/{id}` | Assessment with questions | Enrolled LEARNER (no answers), owner TRAINER, ADMIN | 200 `AssessmentResponse` | 403, 404 |
| 8 | `POST /assessments/{id}/attempts` **baseline** | Submit and score an attempt | Enrolled LEARNER | 201 `AttemptResultResponse` | 400 `INVALID_ANSWER`, 403 `NOT_ENROLLED`, 409 `MAX_ATTEMPTS_REACHED`, 409 `ASSESSMENT_NOT_PUBLISHED` |
| 9 | `GET /assessments/{id}/attempts/me` | My attempt history | LEARNER | 200 list of `AttemptResultResponse` | 403 |
| 10 | `GET /attempts/{id}` | One attempt result | Owner LEARNER, course-owner TRAINER, ADMIN | 200 `AttemptResultResponse` | 403, 404 |

Errors use the shared error shape: `timestamp, status, code, message, path, fieldErrors, traceId`.

## 4. Request and response examples

**1. Enrol** — `POST /api/v1/courses/42/enrolments` (no body)

```json
201 Created
{
  "id": 501,
  "courseId": 42,
  "courseTitle": "Java Fundamentals",
  "status": "ACTIVE",
  "enrolledAt": "2026-12-01T14:00:00Z",
  "completedAt": null
}
```

```json
409 Conflict
{
  "timestamp": "2026-12-01T14:00:05Z",
  "status": 409,
  "code": "ENROLMENT_DUPLICATE",
  "message": "You are already enrolled in this course.",
  "path": "/api/v1/courses/42/enrolments",
  "fieldErrors": [],
  "traceId": "a1b2c3d4"
}
```

**4. Create assessment** — `POST /api/v1/courses/42/assessments`

```json
{
  "title": "Module 1 Quiz",
  "description": "Covers variables and types",
  "passMarkPercent": 70,
  "timeLimitMinutes": 15,
  "maxAttempts": 3,
  "questions": [
    {
      "text": "Which type holds whole numbers?",
      "type": "SINGLE_CHOICE",
      "points": 2,
      "options": [
        { "text": "int", "correct": true },
        { "text": "String", "correct": false },
        { "text": "boolean", "correct": false }
      ]
    },
    {
      "text": "Java is statically typed.",
      "type": "TRUE_FALSE",
      "points": 1,
      "options": [
        { "text": "True", "correct": true },
        { "text": "False", "correct": false }
      ]
    }
  ]
}
```

**7. Get assessment as a learner** — `correct` is always `null`

```json
{
  "id": 77, "courseId": 42, "title": "Module 1 Quiz",
  "description": "Covers variables and types",
  "passMarkPercent": 70, "timeLimitMinutes": 15, "maxAttempts": 3,
  "status": "PUBLISHED",
  "questions": [
    { "id": 901, "text": "Which type holds whole numbers?", "type": "SINGLE_CHOICE", "points": 2, "order": 1,
      "options": [
        { "id": 1, "text": "int", "order": 1, "correct": null },
        { "id": 2, "text": "String", "order": 2, "correct": null },
        { "id": 3, "text": "boolean", "order": 3, "correct": null }
      ] },
    { "id": 902, "text": "Java is statically typed.", "type": "TRUE_FALSE", "points": 1, "order": 2,
      "options": [
        { "id": 4, "text": "True", "order": 1, "correct": null },
        { "id": 5, "text": "False", "order": 2, "correct": null }
      ] }
  ]
}
```

**8. Submit attempt** — `POST /api/v1/assessments/77/attempts`

```json
{
  "answers": [
    { "questionId": 901, "selectedOptionId": 1 },
    { "questionId": 902, "selectedOptionId": 5 }
  ]
}
```

```json
201 Created
{
  "attemptId": 3001,
  "assessmentId": 77,
  "attemptNumber": 1,
  "score": 2,
  "maxScore": 3,
  "scorePercent": 66.67,
  "passed": false,
  "submittedAt": "2026-12-01T14:20:00Z",
  "questionResults": [
    { "questionId": 901, "selectedOptionId": 1, "correct": true,  "pointsAwarded": 2 },
    { "questionId": 902, "selectedOptionId": 5, "correct": false, "pointsAwarded": 0 }
  ]
}
```

## 5. What M4 needs from other modules

| From | Need | Suggested method |
| --- | --- | --- |
| M1 | Current user id, role and team_id from the JWT | `CurrentUserProvider.get()` |
| M2 | Course exists, is published, who owns it, its title | `CourseQueryService.findCourseSummary(courseId)` |

## 6. What M4 offers other modules

| To | Offer | Method |
| --- | --- | --- |
| M3 | Can this learner see this course's content? | `EnrolmentQueryService.isActivelyEnrolled(learnerId, courseId)` |
| M5 | Can this learner review this course? | `EnrolmentQueryService.findCompletedEnrolment(learnerId, courseId)` |
| M6 | Enrolment created, attempt graded | `EnrolmentCreatedEvent`, `AttemptGradedEvent` — published after commit |

## 7. Open questions for HD1

- [ ] Migration file name/number: `V4__m4_enrolment_assessment.sql` assumed — M1 to confirm.
- [ ] Table names for M1/M2: `users` and `courses` assumed.
- [ ] Is `team_id` a plain number, or a foreign key to a `teams` table?
- [ ] Does completing all required lessons (M3) mark the enrolment COMPLETED, or is passing an assessment also required?
- [ ] MVP question types limited to SINGLE_CHOICE and TRUE_FALSE — OK?
