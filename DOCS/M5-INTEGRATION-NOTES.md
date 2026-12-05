# M5 Reviews & Learner Feedback - Integration Notes

What my module (M5, `com.revature.lms.review`) must match so it merges cleanly with the team.
Checked with `git fetch` on **2026-12-04** (re-checked after Bhavik pulled develop into feature-m5,
merge f0e7651) against these remote heads:

| Branch | Head | On develop? |
|---|---|---|
| origin/develop | 2558497 "Merge M1, M2, and M6 backend modules into dev" (was aeafdf2 at the pull) | - |
| origin/feature-m1 | 29f59a7 | **Yes, merged** |
| origin/feature-m2 | bcb98ce | **Yes, merged** (2558497) |
| origin/feature-m3 | ac048ef | Yes (base of everyone, PR #1) |
| origin/feature-m4 | 6d7d29d | No |
| origin/feature-m6 | 9d0caef | **Yes, merged** (aeafdf2) |

Rule: if it is **on develop, import and use it** (never edit it). If it is only on a feature branch,
read it through my own gateway interface and keep my own small implementation.
Re-check this file after every `git pull origin develop`.

---

## 1. M1 Identity & Security (ON DEVELOP - use it)

### JWT
- HS256, `NimbusJwtDecoder` built in `identity/config/JwtConfiguration` (beans `jwtSecretKey`,
  `jwtEncoder`, `jwtDecoder`).
- Properties (in `application.properties`, shared): `app.security.jwt.secret=${JWT_SECRET_BASE64}`
  (Base64, >= 32 bytes), `app.security.jwt.issuer=https://lms.revature.com`,
  `app.security.jwt.expiration=PT15M`.
- Claims (`identity/security/JwtService.generateToken`): `iss`, `iat`, `exp`, **`sub` = userId (string)**,
  `email`, **`role` = `ADMIN` | `TRAINER` | `LEARNER`**.
- Roles: `identity/domain/enums/RoleName { ADMIN, TRAINER, LEARNER }` (seeded in V2 into `app_role`).

### Authentication object
- `identity/security/LmsJwtAuthenticationConverter` (a `@Component`):
  `sub` -> loads the user from DB, rejects inactive users, reads the **current DB role**
  (not the token's role claim).
- Result: `UsernamePasswordAuthenticationToken(principal = LmsUserPrincipal, credentials = Jwt,
  authorities = [ROLE_<role>])`.
- `identity/security/LmsUserPrincipal(Long userId, String email, RoleName role)`.
- **M5 must:** get the current user from `LmsUserPrincipal` (inject nothing new), and check roles
  with `hasRole("ADMIN")` etc.

### Security chain
- `identity/config/SecurityConfiguration`: ONE chain, **no `securityMatcher`** (catch-all), no `@Order`,
  `@EnableMethodSecurity`, stateless, CSRF off, CORS bean `corsConfigurationSource` (origins from
  `app.cors.allowed-origins`), permits Swagger, `/actuator/health`, `POST /api/v1/auth/register|login`,
  everything else `authenticated()`.
- Its 401/403 bodies are hand-written JSON `{status, error, message}`.
- **M5 must:** have its own `SecurityFilterChain` bean with a **unique bean name**
  (e.g. `reviewSecurityFilterChain`), `securityMatcher` on my URLs only, and an explicit
  `@Order(1)`-style value **lower** than M1's default, so mine runs first for my URLs only.
  Reuse M1's `JwtDecoder` bean and `LmsJwtAuthenticationConverter`. Define **no** `JwtDecoder`,
  `CorsConfigurationSource`, `OpenAPI` or `PasswordEncoder` beans (they would clash).
  Call `.cors(...)` so M1's CORS bean also applies to my chain.

### OpenAPI
- `identity/config/OpenApiConfiguration` defines the `OpenAPI` bean with security scheme
  **`bearerAuth`** (HTTP bearer JWT). **M5 must:** reference `bearerAuth` with
  `@SecurityRequirement(name = "bearerAuth")`, never define a second `OpenAPI` bean.

### Error JSON (develop)
- `identity/presentation/GlobalExceptionHandler` is a **global** `@RestControllerAdvice`
  (no package scope) that also catches `Exception.class` -> 500.
- Its body: `GlobalExceptionHandler.ApiErrorResponse(Instant timestamp, int status, String error,
  String message, String path, Map<String,String> validationErrors)`.
- The HLD / M4 design doc / my prompt use: `timestamp, status, code, message, path, fieldErrors, traceId`.
- **Decision to confirm at "go" (my recommendation):** M5 returns develop's names as a superset:
  `timestamp, status, error, message, path, validationErrors` **plus** `code` (machine code, e.g.
  `DUPLICATE_REVIEW`) and `traceId`. That way the shared frontend helper
  `lib/getApiErrorMessage` (reads `message`) works on my errors, and the HLD's `code`/`traceId` exist.
  My advice is `@RestControllerAdvice(basePackages = "com.revature.lms.review")` with
  `@Order(Ordered.HIGHEST_PRECEDENCE)` so it wins over M1's global handler for my controllers only
  and never touches other modules.

### Frontend (develop)
- `services/api.ts`: shared axios; **adds `Authorization: Bearer` itself** from
  `setApiAccessToken(token)` (called by `contexts/AuthContext`). M5's service must NOT add its own header.
- `types/auth.ts`: `RoleName = "ADMIN" | "TRAINER" | "LEARNER"`; `types/api.ts`: `UserRole` (same),
  `ApiErrorResponse { message?, error?, detail?, errors? }`.
- `lib/api-error.ts`: `getApiErrorMessage(error, fallback)` - reuse it.
- `contexts/AuthContext`: `useAuth()` -> `user`, `isAuthenticated`, `isDemo`, `demoLogin(role)`.
- `app/(protected)/layout.tsx` redirects unauthenticated users to `/auth`; dashboards `/admin`,
  `/trainer`, `/learner`. My routes stay under `src/app/reviews/` (outside that group).
- Theme (`app/globals.css`): `--primary: #243b73` (navy), `--primary-hover: #192d5c`,
  `--text: #20283a`, `--muted: #6d7688`, `--border: #dfe4ed`, `--background: #f4f6fb` (light gray).

### Config files on develop
- `application*.yml` were **replaced by `application*.properties`** (dev / prod / stage / test).
  Test profile: H2 `MODE=PostgreSQL`, `ddl-auto=create-drop`, Flyway off.
- Dev DB URL default: `jdbc:postgresql://localhost:5432/lms?currentSchema=monolith`, env `DB_URL`,
  `DB_USERNAME`, `DB_PASSWORD`; backend `.env` file supported (`backend/.env.example`).
- `pom.xml`: Spring Boot **4.1.3** (was 4.1.2), dependency list reorganised, first blank line removed.
- `frontend/package.json`: `"dev": "next dev --webpack"`.

---

## 2. Database (develop's V1 + V2 are the source of truth)

develop rewrote **V1** (no identity columns, few NOT NULLs, FKs added at the end); V2 = M1 identity.

### `monolith.review` (V1 on develop) - mine to extend with V5_x only
```
review_id BIGINT PK (NO identity!), enrollment_id BIGINT (FK enrollment, UNIQUE uq_enrollment_id),
rating BIGINT (no check), comment VARCHAR, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
```
- My `V5__review_moderation_and_soft_delete.sql` adds `status` (PENDING/APPROVED/REJECTED),
  `is_active`, `moderated_by` (FK user), `moderated_at`, index (status, is_active). Its header comment
  ("confirm version V2") is outdated - fix wording in Part 2 (comment only).
- **Part 2 needs a `V5_1__...` migration** for: identity on `review_id` (+ setval),
  `updated_at`, `rating` NOT NULL + CHECK 1-5, `enrollment_id` NOT NULL, `rejection_reason`,
  comment length check. H2 tests (create-drop) will NOT catch a missing identity - the Postgres
  test must.
- Flyway order on the team: V1, V2 (M1), V4 (M4, not merged), **V5, V5_x (me)**, V6, V6_1 (M6).

### `monolith.enrollment` (V1, owned by M4) - read-only through my gateway
```
enrollment_id BIGINT PK, user_id BIGINT FK user, course_id BIGINT FK course, status VARCHAR,
enrolled_at TIMESTAMPTZ, completed_at TIMESTAMPTZ, UNIQUE (user_id, course_id)
```
- Status values (M4's `EnrolmentStatus`): **`ACTIVE`, `COMPLETED`, `CANCELLED`**
  ("completed" is literally `COMPLETED`). V1 has no CHECK, so my gateway treats
  "completed" as `status = 'COMPLETED'` (current code uses `completed_at IS NOT NULL` - change it).
- Spelling: table/columns are **`enrollment`** (double L); API path is **`/enrolments`** (contract).

### `monolith.course` (V1, owned by M2) - read-only through my gateway
```
course_id BIGINT PK, trainer_id BIGINT NOT NULL FK user, category_id, name VARCHAR(155) NOT NULL,
description, status VARCHAR, is_active BOOLEAN, created_at, updated_at
```
- M5 needs `trainer_id` (trainer owns course -> may see feedback) and `name` (display).

### `monolith."user"` (M1) - only `user_id` FK (+ first/last name for reviewer display, read-only).

---

## 3. M4 Enrolment & Assessment (NOT on develop)
- Branch has Java + migration under a wrong folder **`backend/backend/...`** and a separate table
  `enrolment` (no schema, `team_id`, references `users(id)`) that does not match V1. Not mergeable
  as-is; I don't depend on it.
- No entity/repository for enrolment exists on develop -> my `JdbcEnrollmentGateway` (JdbcTemplate on
  `monolith.enrollment`) stays. M4's design doc promises
  `EnrolmentQueryService.findCompletedEnrolment(learnerId, courseId)` for M5; when it lands on develop,
  swap my gateway implementation to call it (interface unchanged).
- Routes (M4 design doc): `POST /api/v1/courses/{courseId}/enrolments`, `GET /api/v1/enrolments/me`.
  Frontend pages `/enrolments`, `/enrolments/[enrolmentId]`, `/courses/[courseId]`.
- M4 design doc error shape = `timestamp, status, code, message, path, fieldErrors, traceId`.

## 4. M2 Course Management (ON DEVELOP since 2558497 - re-checked 2026-12-04 evening)
- Entity `course/domain/Course` on `monolith.course`: course_id (IDENTITY), trainer_id, `name`, description,
  category_id, status. **No `is_active` field.** `CourseStatus { DRAFT, AVAILABLE, ARCHIVED, UNAVAILABLE }`.
- Routes `api/courses` (no `/v1`), `/api/courses/{id}`, `/api/courses/trainer/{trainerId}`.
- Impact on M5 (handled, my files only):
  - My `JdbcReviewCourseGateway` reads `trainer_id`, `name` and `COALESCE(is_active, TRUE)`, so courses M2
    creates (is_active NULL) count as active. Kept the gateway (no edit of M2 code needed).
  - In H2 tests Hibernate now creates `monolith.course` from M2's entity (without is_active): my test SQL and
    `DOCS/m5-demo/h2-bootstrap.sql` add it with `ADD COLUMN IF NOT EXISTS` (patch 15).
  - Demo/test course status values use M2's enum (`AVAILABLE`), never anything else.
- Verified: my full working tree merged with origin/develop 2558497 (merge-tree, no conflicts) builds and
  passes 123 tests (all 104 review tests + LmsApplicationTests + NotificationApiTest).
- Problems on develop that are **M2's**, not mine (see "Needs Bhavik" in M5-COMMIT-QUEUE.md):
  root `frontend/app/` makes Next ignore every `frontend/src/app` route; `Course.courseId` is IDENTITY but V1's
  `course_id` has no identity on PostgreSQL.

## 5. M6 Notifications (ON DEVELOP since aeafdf2 - use it)
- `notification/NotificationService` listens with
  `@TransactionalEventListener(fallbackExecution = true)` for
  `NotificationService.NotificationEvent(recipientId, NotificationType type, title, message, priority)`.
- `NotificationType` already has **`REVIEW_MODERATED`** (LOW priority).
- `NotificationService.onNotificationEvent` = `@TransactionalEventListener(fallbackExecution = true)` +
  `@Transactional(REQUIRES_NEW)`: it saves the notification only after the publisher's transaction commits.
- M6's `NotificationExceptionHandler` is scoped (`assignableTypes` = its controllers) with
  `@Order(HIGHEST_PRECEDENCE)` - the same pattern M5 uses. M6 has no SecurityFilterChain of its own.
- Because M6 is on develop, M5 **uses** it: `review.event.ReviewNotificationBridge` (plain
  `@EventListener`, runs inside my transaction) turns `ReviewModeratedEvent` into
  `NotificationService.NotificationEvent(learnerId, REVIEW_MODERATED, ...)`; M6 then saves it after commit
  (nothing is sent if my transaction rolls back). M6's code is imported, never edited.
- **M5 also publishes its own events** (stable contract for anyone else):
  `ReviewSubmittedEvent` and `ReviewModeratedEvent` in `com.revature.lms.review.event`, published
  inside the transaction so `@TransactionalEventListener` receives them **after commit**.
  Fields will be documented in "For M6" (Part 2): reviewId, enrollmentId, courseId, learnerId,
  trainerId, rating, status, reason, moderatedBy, occurredAt.
- Migrations V6 / V6_1 alter `monolith.notification` only - no overlap with mine.

---

## 6. Shared files - current differences between feature-m5 and develop

| File | feature-m5 vs base | develop vs base | Merge result |
|---|---|---|---|
| `backend/pom.xml` | removed first blank line | same removal + Boot 4.1.3 + re-ordered deps | Clean (identical hunk). |
| `frontend/.env.development` | `+NEXT_PUBLIC_USE_MOCKS=true` | unchanged | Clean. M6 adds the **same** line (identical, no conflict). |
| `frontend/package.json` | unchanged | `dev` script changed | Clean. |
| V1 migration | unchanged | rewritten | Clean (I never touch it). |

Read-only check `git merge-tree --write-tree HEAD origin/develop` on 2026-12-04 (before cleanup):
**no conflicts**. After the pull, develop (aeafdf2) is fully contained in feature-m5.

Migrations now on feature-m5: V1, V2 (M1), V5 (me), V6, V6_1 (M6). Mine: V5_1 (Part 2).

## 7. What M5 offers others
- **For M2/M4 (links):** frontend `/reviews/course/{courseId}` (public course reviews page),
  `/reviews/new?enrolmentId={id}` (opens the form for that enrolment; friendly message if not completed / not
  yours / already reviewed), `/reviews` (learner home). API: `GET /api/v1/courses/{courseId}/reviews`,
  `GET /api/v1/courses/{courseId}/rating-summary`, `POST /api/v1/enrolments/{enrolmentId}/reviews`,
  `GET /api/v1/reviews/eligible` (learner's enrolments with course, trainer and review state).
- **Stable columns I read (please keep):** `enrollment(enrollment_id, user_id, course_id, status, completed_at)`
  with status `COMPLETED` / `ACTIVE` / `CANCELLED`; `course(course_id, trainer_id, name, is_active)`.
- **For M6:** `ReviewSubmittedEvent` and `ReviewModeratedEvent` (published in the review transaction);
  `ReviewNotificationBridge` already turns moderation into M6 `NotificationEvent(REVIEW_MODERATED)`.
