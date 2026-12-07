# Learning Content and Delivery

M3 lets trainers build an ordered curriculum and lets enrolled learners open the content, use supplementary resources, and track their progress.

The M3 routes use the shared LMS design tokens. The trainer uses a modal to edit content, and the learner uses a curriculum sidebar and a lesson panel that stack on narrow screens.

## Normal M1/JWT integration

Sign in through `/auth`. The shared navigation offers **Learning content** to
trainers and admins and **My Learning** to learners. The editor and learner
pages use the M1 session token through the shared Axios client.
Direct-route role checks are backed by backend ownership and enrollment checks.

The M2 `AVAILABLE` status is treated as published by M3; legacy `PUBLISHED`
rows remain readable for compatibility. Trainer/admin content access resolves
ownership from `monolith.course`. Learner access checks
`monolith.enrollment` for `ACTIVE` or `COMPLETED` rows. The repository has no
manual enrollment endpoint in M3; learners enrol through M4's
`POST /api/v1/courses/{courseId}/enrolments` endpoint before opening content.

## Start the integrated application

Configure Java 25, Node 24, PostgreSQL, and the M1 JWT signing secret using the
[repository setup instructions](../README.md). Start the backend and frontend
from separate terminals.

```sh
cd backend
./mvnw spring-boot:run
```

```sh
cd frontend
npm run dev
```

Sign in at `/auth`. Trainers can open **Manage Content** from **My Courses** or
select a course under **Learning content**. An eligible enrolled learner can
open an authorized course link. My Learning requires the M4 enrollment-list API.

In [Swagger UI](http://localhost:8080/swagger-ui/index.html), use the bearer
scheme with an M1 access token.

| Frontend route | Purpose |
| --- | --- |
| `/content` | Select a trainer course or open My Learning as a learner. |
| `/learner/learning` | List M4 enrolments with M3 progress and open eligible courses. |
| `/trainer/courses/{courseId}/content` | Create and edit modules, lessons, and resource links, reorder active siblings, and deactivate content. |
| `/learn/courses/{courseId}` | Browse lessons and resources, resume an in-progress lesson, and mark lessons complete. |

### Troubleshooting

| Symptom | What to check |
| --- | --- |
| Backend fails before startup | Confirm Java 25, the PostgreSQL URL and credentials, and the M1 JWT signing secret. |
| Browser cannot reach the server | Confirm the backend port and `NEXT_PUBLIC_API_URL`. Restart Next.js after changing its public environment variables. Check the configured CORS origins. |
| 401 | Sign in through M1 or supply a valid bearer token in Swagger. |
| 403 or 404 | Check the role, printed course ID, course publication, ownership, and active enrollment. |
| 409 when saving a position | Refresh the editor and choose a free position. Inactive siblings still occupy their positions. Use the move buttons to swap active siblings. |
| MongoDB monitor reports connection refused | The shared application starts a Mongo client. If nothing is listening locally, it logs a refusal. M3 persists to PostgreSQL and its tested flows can continue. |
| My Learning cannot load enrolments | Confirm the M4 `/api/v1/enrolments/me` endpoint, M1 bearer token, and PostgreSQL migration V7 are available. |

## Architecture and request flow

```mermaid
flowchart LR
    A[Next.js trainer or learner workspace] --> B[Axios content client]
    B --> C[Spring Security]
    C --> D[ContentController and request validation]
    D --> E[ContentService or ProgressService]
    E --> F[ContentPermissions and team access contract]
    E --> G[Spring Data JPA repositories]
    G --> H[(PostgreSQL monolith schema)]
    E --> I[Response DTO]
    I --> B
```

**Example: completing a lesson.** The learner clicks **Mark complete**. `LearnerCourse` calls the Axios client with the course, module, and lesson from the selected item. The controller validates the IDs and the `ProgressRequest`. `ProgressService.update` resolves the learner's enrollment from their authenticated identity, checks that the lesson is active and belongs to that course, and locks the lesson row during the write. It records or updates the progress row with server timestamps. The UI then reloads the course progress summary.

### Backend classes to know

| Class or group | What it does |
| --- | --- |
| `CourseModule`, `Lesson`, `LessonResource`, `LessonProgress` | Map existing tables with `@Entity`, explicit `@Table` and `@Column`, and `@GeneratedValue(IDENTITY)`. Scalar parent IDs preserve the existing foreign keys without importing another module's JPA classes. |
| `ContentTimestamps` | Shares audit mappings using `@MappedSuperclass`. PostgreSQL supplies timestamp defaults and the update trigger. Hibernate's `@Generated` reads their values back. |
| `LessonType`, `ResourceType`, `LessonProgressStatus` | Keep valid types and statuses readable. `@Enumerated(STRING)` persists names. Allowed values are provisional because V1 uses varchar and the team has no agreed values. |
| Four JPA repositories | Derive SQL from method names. `findByModuleIdAndActiveTrueOrderByPositionAsc` reads active lessons in one module and orders them. Pessimistic write locks protect reorder and progress operations during their transactions. |
| `ModuleRequest`, `LessonRequest`, `ResourceRequest`, `ReorderRequest`, `ProgressRequest` | Define accepted JSON fields. Bean Validation checks required values, lengths, positive IDs and positions, and nested list values. |
| `ModuleResponse`, `LessonResponse`, `ResourceResponse`, `CourseContentResponse`, `LessonProgressResponse`, `CourseProgressResponse` | Define response JSON independently of JPA and include derived progress information. |
| `ContentController` and `ContentErrors` | Translate HTTP into service calls and expose Swagger operations. The scoped advice reports validation and conflict errors without exposing SQL. M1's filter chain owns authentication failures during team integration. |
| `ContentPermissions` and `ContentAccess` | Apply ownership, publication, and enrolment checks. `MonolithContentAccess` reads the authenticated user ID from M1’s principal and checks the shared course and enrolment tables. |
| `ContentService` | Manages curriculum and filters learner content. Reordering locks siblings and moves active rows through temporary unused positions before assigning their final slots. Both writes commit or roll back together. Inactive rows retain their positions. |
| `ProgressService` | Updates progress in a transaction. Retries keep the original timestamps and cannot reverse completion. The summary counts active required lessons in active modules. Zero required lessons means there is no required content left. |
| `ContentResponses` | Converts entities to response records and represents missing progress as `NOT_STARTED`. |
| `MonolithContentAccess` | Resolves trainer ownership, publication status, active state, and eligible enrolments from the shared M2/M4 tables in normal JWT mode. |

### Frontend components to know

| Component or file | What it does |
| --- | --- |
| `ActionButton` | An atom that gives standard buttons consistent interaction and focus styles. |
| `Field`, `OrderControls`, `LessonBody` | Molecules for labeled form fields, sibling move controls, and content/resource rendering. URL links are checked before they become clickable. |
| `ContentWorkspace` | Opens a course using the shared M1 session. The API enforces access. |
| `ContentShell` | Reuses the authenticated app navigation and shared design tokens. |
| `TrainerEditor` and `EditorForm` | Present modules, lessons and resources, gather form values, and refresh from PostgreSQL-backed APIs after a write. The first proposed position is one past all occupied positions. |
| `LearnerCourse` | Chooses an in-progress lesson on entry when available, displays required and optional statuses, and refreshes the progress summary after a write. |
| `contentApi.ts` and `types.ts` | Send typed requests through the team's existing Axios instance and describe the request and response shapes. |

## API reference

All paths below are relative to `/api/v1/courses/{courseId}/content`. IDs and positions are positive integers. Normal app requests use `Authorization: Bearer <M1 access token>` from the shared frontend API client. `Owner` includes an admin and the owning trainer. `Learner` means the authenticated learner must meet the enrollment policy for a published, active course.

| Method | Path | Role | Request | Success |
| --- | --- | --- | --- | --- |
| GET | Base path | Owner or learner | None | 200 course curriculum |
| GET | `/editor` | Owner | None | 200 curriculum including inactive rows |
| POST | `/modules` | Owner | Module | 201 module |
| PUT | `/modules/{moduleId}` | Owner | Module | 200 module |
| DELETE | `/modules/{moduleId}` | Owner | None | 204 soft deactivation |
| PUT | `/modules/order` | Owner | Reorder | 204 |
| POST | `/modules/{moduleId}/lessons` | Owner | Lesson | 201 lesson |
| PUT | `/modules/{moduleId}/lessons/{lessonId}` | Owner | Lesson | 200 lesson |
| DELETE | `/modules/{moduleId}/lessons/{lessonId}` | Owner | None | 204 soft deactivation |
| PUT | `/modules/{moduleId}/lessons/order` | Owner | Reorder | 204 |
| POST | `/modules/{moduleId}/lessons/{lessonId}/resources` | Owner | Resource | 201 resource |
| PUT | `/modules/{moduleId}/lessons/{lessonId}/resources/{resourceId}` | Owner | Resource | 200 resource |
| GET | `/progress` | Learner | None | 200 course progress |
| PUT | `/modules/{moduleId}/lessons/{lessonId}/progress` | Learner | Progress | 200 lesson progress |

| Shape | JSON example or fields |
| --- | --- |
| Module request | `{"title":"Getting started","description":"Overview","position":1}` |
| Lesson request | `{"title":"Keyboard navigation","content":"Try Tab.","lessonType":"TEXT","position":1,"required":true}` |
| Resource request | `{"title":"Guide","resourceType":"LINK","resourceUrl":"https://example.test/guide","position":1}` |
| Reorder request | `{"orderedIds":[12,10]}`. Include each active sibling exactly once. |
| Progress request | `{"status":"COMPLETED"}`. `IN_PROGRESS` is also accepted. |
| Course curriculum response | `courseId`, then `modules` with module fields, `id`, `courseId`, `active`, and ordered `lessons`. Lessons add `id`, `moduleId`, `active`, and ordered `resources`. Resources add `id` and `lessonId`. |
| Course progress response | `courseId`, `requiredLessonCount`, `completedRequiredLessonCount`, `contentComplete`, and `lessons`. |
| Lesson progress response | `lessonId`, `status`, `startedAt`, and `completedAt`. Timestamps use UTC ISO-8601 strings or null. |
| M3 error response | `timestamp`, `status`, `code`, `message`, `path`, `fieldErrors`, and optional trace information. |

Errors include 400 for invalid input, 401 for missing or invalid authentication,
403 for denied access, 404 for an absent or out-of-scope ID, and 409 for a
conflicting change. A 503 indicates the configured access adapter is
unavailable.

## Run the tests

```sh
cd backend
./mvnw test
./mvnw package
./mvnw verify
```

`verify` also checks the repository-wide JaCoCo minimum. The backend coverage report is at `backend/target/site/jacoco/index.html`.

```sh
cd frontend
npm run lint
npm run test:coverage -- --runInBand
npx tsc --noEmit
npm run build
```

For the browser workflow, start the integrated app with a disposable test
database. Use M1 test accounts for a trainer and learner, a published test
course owned by the trainer, and an eligible learner enrollment. The spec
changes that course and skips when the required environment values are absent.

```sh
export CYPRESS_m3CourseId="$TEST_COURSE_ID"
export CYPRESS_m3TrainerEmail="$TEST_TRAINER_EMAIL"
export CYPRESS_m3TrainerPassword="$TEST_TRAINER_PASSWORD"
export CYPRESS_m3LearnerEmail="$TEST_LEARNER_EMAIL"
export CYPRESS_m3LearnerPassword="$TEST_LEARNER_PASSWORD"
cd frontend
npx cypress run
```

## Team integration status

- **M1:** Integrated. The frontend uses the shared session and JWT API client; the backend resolver accepts the verified numeric subject from M1's converter.
- **M2:** Integrated. `MonolithContentAccess` reads course owner, active state, and publication status from the existing tables. `AVAILABLE` is the current published status; `PUBLISHED` is accepted for legacy records.
- **M4:** Integrated. Enrolment creation, learner enrolment lists, and assessment APIs use the shared schema. M3 progress events complete an ACTIVE enrolment when all active required lessons in active modules are complete.
- **M5 and M6:** M5 reads the shared enrolment status; M6 receives M4 enrolment-created, course-completed, and assessment-graded notification events. M3 does not write review or notification data directly.
- **Resource policy:** Resource metadata can be created and edited. `lesson_resource` has no soft-delete flag, so resource removal needs a team-approved policy. Video lessons open their linked video. Uploading, streaming, and transcoding are outside this implementation.
- **Scale:** Curriculum reads use straightforward queries per module and lesson. If large courses warrant it, measure and batch those reads. Concurrent position conflicts are resolved by PostgreSQL constraints and reported as 409.
