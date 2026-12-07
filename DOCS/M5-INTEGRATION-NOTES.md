# M5 Reviews & Learner Feedback - Integration Notes

How the M5 module (`com.revature.lms.review`, including `com.revature.lms.review.trainerfeedback`) fits together
with the other modules. State of `develop` at **ce42a2c** (M1, M2, M3 and M6 merged; M4 not merged yet).

General rule followed by M5: code that is on `develop` is imported and used, never edited. Data owned by a module
that is not on `develop` yet (M4 enrolments) is read through an M5 gateway interface with a small JDBC
implementation, so it can be swapped for the owning module's service later without changing M5's services.

---

## 1. M1 Identity & Security

### JWT
- HS256; decoder/encoder beans in `identity/config/JwtConfiguration`.
- Properties (shared `application.properties`): `app.security.jwt.secret=${JWT_SECRET_BASE64}` (Base64, >= 32 bytes),
  `app.security.jwt.issuer`, `app.security.jwt.expiration=PT15M`.
- Claims: `sub` = user id, `email`, `role` = `ADMIN` | `TRAINER` | `LEARNER`.

### Authentication object
- `identity/security/LmsJwtAuthenticationConverter` loads the user from the database on every request (inactive users
  are rejected, the **current database role** is used) and produces `LmsUserPrincipal(userId, email, role)` with
  authority `ROLE_<role>`.
- M5 reads the current user from `LmsUserPrincipal` and checks roles with `hasRole(...)`.

### Security chain
- M1's `SecurityConfiguration` is the catch-all chain (no `securityMatcher`).
- M5 has its own chain `reviewSecurityFilterChain` (`review/security/ReviewSecurityConfig`): `securityMatcher` on the
  M5 URLs only, `@Order(20)` so it runs before M1's chain for those URLs, M1's `JwtDecoder` and converter reused,
  M1's CORS configuration applied. M5 defines **no** `JwtDecoder`, CORS, `OpenAPI` or `PasswordEncoder` beans.
- 401 = missing/invalid token (`code: UNAUTHENTICATED`); 403 = valid token, not allowed (`ACCESS_DENIED` or a
  specific ownership code such as `NOT_COURSE_TRAINER`).

### OpenAPI
- M1's `OpenApiConfiguration` defines the `bearerAuth` scheme; every M5 endpoint uses
  `@SecurityRequirement(name = "bearerAuth")` and documents 400/401/403/404/409.

### Error JSON
- M1's `GlobalExceptionHandler` is global. M5's `ReviewExceptionHandler` is limited to M5 controllers
  (`assignableTypes`) with `@Order(HIGHEST_PRECEDENCE)`, so it never affects other modules.
- M5 error body (superset of develop's fields): `timestamp, status, error, code, message, path, validationErrors, traceId`.
  `message` works with the shared frontend helper; `code` is a stable machine code (e.g. `DUPLICATE_REVIEW`).

### Frontend
- `services/api.ts` (shared axios) adds `Authorization: Bearer` itself; M5 services never add the header.
- `contexts/AuthContext`: `useAuth()` -> `user`, `accessToken`, `isAuthenticated`, `login`, `logout`; the token is kept
  in sessionStorage (`lms.accessToken`), so a reload stays signed in.
- `app/(protected)/layout.tsx` wraps the dashboards with `components/layout/AuthenticatedNav`. M5 routes live in
  `src/app/reviews/` with their own layout; when a user is signed in, the review shell renders the same
  `AuthenticatedNav` plus a "Reviews" sub-navigation.
- Styling uses the shared theme tokens from `app/globals.css` (`bg-background`, `bg-surface`, `text-primary`,
  `border-border`, ...) and the shared classes `ui-button`, `ui-button--primary`, `form-control`, `page-title`,
  `app-header`, `app-content` (see `components/reviews/review-ui.ts`).

---

## 2. Database

Flyway migrations owned by M5: `V8`, `V8_1`, `V8_2` (only M5 tables; numbered `V5`, `V5_1`, `V5_2` before the
merge into develop). Other modules' tables are read, never altered.

### `monolith.review` (V1 + V6_2 + V8 + V8_1)
- V1: `review_id`, `enrollment_id` (UNIQUE), `rating`, `comment`, `created_at`.
- V6_2 (shared): database-generated `review_id` (identity).
- V8: `status` (PENDING / APPROVED / REJECTED), `is_active` (soft delete), `moderated_by`, `moderated_at`.
- V8_1: identity sequence synchronised, `course_id` and `user_id` copied from the enrolment, `updated_at`,
  `rejection_reason`, rating CHECK 1-5, NOT NULL rules, comment length check.

### `monolith.trainer_feedback_request` and `monolith.trainer_feedback_response` (V8_2)
- Request: `course_id`, `trainer_id`, `status` (OPEN / CLOSED), optional `message` (500), `opens_at`, optional
  `closes_at`, `closed_at`. At most one OPEN request per course (partial unique index).
- Response: `request_id`, `learner_id`, `overall_rating` (required), optional `clarity_rating`, `pace_rating`,
  `helpfulness_rating`, `engagement_rating` (all CHECK 1-5), optional `comment` (1000).
  `UNIQUE (request_id, learner_id)` = one answer per learner and request.

### Tables read from other modules (please keep these columns stable)
- `enrollment(enrollment_id, user_id, course_id, status, completed_at)` - status values `ACTIVE`, `COMPLETED`,
  `CANCELLED`. Reviews need `COMPLETED`; trainer feedback accepts `ACTIVE` or `COMPLETED`.
  Spelling: table `enrollment`, API path `/enrolments`.
- `course(course_id, trainer_id, name, is_active)` - `is_active` NULL counts as active (M2's entity has no such field).
- `"user"(user_id, first_name, last_name, email)` - display names only.

---

## 3. M4 Enrolment (not on develop yet)
- M5 reads enrolments through `EnrollmentGateway` / `FeedbackEnrollmentGateway` with JDBC implementations on
  `monolith.enrollment`. When M4's enrolment query service is on `develop`, only these implementations change.

## 4. M2 Course Management
- `course/domain/Course` on `monolith.course`, statuses `DRAFT, AVAILABLE, ARCHIVED, UNAVAILABLE`, routes under `/api/courses`.
- M5 reads courses through `CourseGateway` (`trainer_id`, `name`, `COALESCE(is_active, TRUE)`); demo and test data use
  M2's status values.

## 5. M6 Notifications
- M6 saves `NotificationService.NotificationEvent(recipientId, type, title, message, priority)` after the publishing
  transaction commits (`@TransactionalEventListener(fallbackExecution = true)`).
- M5 publishes its own events inside its transactions (stable contract):
  - `ReviewSubmittedEvent(reviewId, enrolmentId, courseId, learnerId, rating, resubmitted, occurredAt)`
  - `ReviewModeratedEvent(reviewId, enrolmentId, courseId, courseName, learnerId, status, reason, moderatorId, occurredAt)`
  - `FeedbackRequestedEvent(requestId, courseId, courseName, trainerId, message, closesAt, learnerIds, occurredAt)`
- Bridges in M5 turn them into M6 notifications: `ReviewNotificationBridge` (`REVIEW_MODERATED`) and
  `TrainerFeedbackNotificationBridge` (`SYSTEM`, one per enrolled learner). M6 code is not changed.

---

## 6. What M5 offers other modules
- **Pages to link to:** `/reviews` (learner home), `/reviews/course/{courseId}` (public course reviews),
  `/reviews/new?enrolmentId={id}` (review form for an enrolment), `/reviews/trainer` (trainer course feedback),
  `/reviews/moderation` (admin), `/reviews/teaching` (trainer: private teaching feedback),
  `/reviews/feedback/{requestId}` (learner: answer a feedback request), `/reviews/insights` (admin: trainer insights).
- **Review API:** `POST /api/v1/enrolments/{enrolmentId}/reviews`, `GET /api/v1/reviews/me`, `GET /api/v1/reviews/eligible`,
  `PUT|DELETE /api/v1/reviews/{reviewId}`, `GET /api/v1/courses/{courseId}/reviews`,
  `GET /api/v1/courses/{courseId}/rating-summary`, `GET /api/v1/reviews/moderation[/stats]`,
  `PATCH /api/v1/reviews/{reviewId}/approve|reject`, `GET /api/v1/reviews/trainer/courses[/{courseId}]`.
- **Trainer feedback API** (role in the URL): `/api/v1/trainer-feedback/trainer/**` (TRAINER),
  `/api/v1/trainer-feedback/learner/**` (LEARNER), `/api/v1/trainer-feedback/admin/**` (ADMIN, read-only).

## 7. Integration notes
- **Flyway after the renumbering (V5/V5_1/V5_2 -> V8/V8_1/V8_2):**
  - Build with `clean` (`.\mvnw.cmd clean ...`, or Project > Clean in Eclipse). Maven and Eclipse copy renamed
    resources but do not delete the old ones, so a stale `target/classes/db/migration/V5__*.sql` makes Flyway run the
    review migrations twice and fail at V8 with `column "status" of relation "review" already exists`.
  - A local database that still has versions 5 / 5.1 / 5.2 in `flyway_schema_history` must be recreated (Flyway
    reports them as applied but missing locally). Reload the demo data with `DOCS/m5-demo/m5-demo-seed.sql`.
  - The V8 files are unchanged since the merge, so databases that already applied V8 keep valid checksums.
- **JWT secret in tests:** `SecurityContextTest` (M1) and `ContentWorkflowTests` (M3) need `JWT_SECRET_BASE64`
  (environment variable or `backend/.env`); without it they error. M5 tests do not depend on it.
- **Navigation:** `components/layout/AuthenticatedNav` has no Reviews links yet. Suggested entries:
  LEARNER `/reviews` "Reviews"; TRAINER `/reviews/trainer` "Course feedback", `/reviews/teaching` "Teaching feedback";
  ADMIN `/reviews/moderation` "Reviews", `/reviews/insights` "Trainer insights".
- **PostgreSQL tests:** schema and flow tests for M5 run only when `POSTGRES_PASSWORD` is set; they create their own
  databases (`lms_m5_*`) and never touch `lms` / `lms_dev`.
