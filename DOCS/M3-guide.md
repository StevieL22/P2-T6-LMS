# Learning Content and Delivery

M3 lets trainers build an ordered curriculum and lets enrolled learners open the content, use supplementary resources, and track their progress. The standalone demo uses the same Next.js screens, Spring controllers, services, JPA entities, and PostgreSQL tables used by the M3 feature.

The M3 routes use the shared LMS design tokens. The trainer uses a modal to edit content, and the learner uses a curriculum sidebar and a lesson panel that stack on narrow screens.

## Normal M1/JWT integration

Sign in through `/auth` and use the shared authenticated navigation's
**Learning content** link. `/content` offers the workspace allowed for the
current role. The editor and learner pages use the M1 session token through
the shared Axios client instead of asking for a manually pasted token.
Direct-route role checks are backed by backend ownership and enrollment checks.

The M2 `AVAILABLE` status is treated as published by M3; legacy `PUBLISHED`
rows remain readable for compatibility. Trainer/admin content access resolves
ownership from `monolith.course`. Learner access checks
`monolith.enrollment` for `ACTIVE` or `COMPLETED` rows. The repository has no
enrollment API, so a newly registered learner cannot open a course until a
valid enrollment exists.

## Start the local demo

Use Java 25, Maven, Node 24, the existing frontend dependencies, and a local PostgreSQL instance. Use a dedicated database named `lms_m3_demo`. Run each command block from the repository root in Bash or Zsh unless a command changes the directory.

1. Create the dedicated PostgreSQL database using your local database login. A fresh database is useful for rehearsals. Keep existing databases and demo records intact.

   ```sh
   createdb -h 127.0.0.1 -p 5432 -U your_local_postgres_user lms_m3_demo
   ```

2. Start the backend with two distinct passwords you choose for the local demo accounts. The prompts keep input out of shell history. Set PostgreSQL's actual password when prompted. The demo uses PostgreSQL only.

   ```sh
   printf 'PostgreSQL password: '; stty -echo; read -r DB_PASSWORD; stty echo; printf '\n'
   printf 'M3 trainer password: '; stty -echo; read -r M3_DEMO_TRAINER_PASSWORD; stty echo; printf '\n'
   printf 'M3 learner password: '; stty -echo; read -r M3_DEMO_LEARNER_PASSWORD; stty echo; printf '\n'
   export DB_PASSWORD M3_DEMO_TRAINER_PASSWORD M3_DEMO_LEARNER_PASSWORD
   export DB_USERNAME=your_local_postgres_user
   export DB_URL=jdbc:postgresql://127.0.0.1:5432/lms_m3_demo?currentSchema=monolith
   export JWT_SECRET_BASE64="$(openssl rand -base64 32)"
   export SPRING_PROFILES_ACTIVE=dev,m3-demo
   export SERVER_PORT=8080
   cd backend
   ./mvnw spring-boot:run
   ```

   Flyway creates the existing `monolith` schema and applies V1. Hibernate validates the mappings at startup. Open [Swagger UI](http://localhost:8080/swagger-ui/index.html) to try the endpoints with either demo account.

3. Seed the local database after the backend starts. Use the `demo_course_id` printed by the script. The script inserts missing fixture rows, keeps existing rows, and rejects databases with another name. Fixtures live outside Flyway. [Demo SQL](../backend/demo/m3-demo.sql)

   ```sh
   psql -h 127.0.0.1 -p 5432 -U your_local_postgres_user -d lms_m3_demo -f backend/demo/m3-demo.sql
   ```

4. Start the frontend and open [Learning content](http://localhost:3000/content). Enter the printed course ID. Each role page supplies its demo username and asks for the corresponding password.

   ```sh
   cd frontend
   NEXT_PUBLIC_M3_DEMO=true NEXT_PUBLIC_API_URL=http://localhost:8080 npm run dev
   ```

   `NEXT_PUBLIC_API_URL` is the backend origin. The Axios feature client appends `/api/v1`. For a production-style local demo, set the same public variables when running `npm run build`, then run `npm run start`.

| Frontend route | Purpose |
| --- | --- |
| `/content` | Open a trainer or learner workspace by course ID. |
| `/trainer/courses/{courseId}/content` | Create and edit modules, lessons, and resource links, reorder active siblings, and deactivate content. |
| `/learn/courses/{courseId}` | Browse lessons and resources, resume an in-progress lesson, and mark lessons complete. |

### Troubleshooting

| Symptom | What to check |
| --- | --- |
| Backend fails before startup | Confirm Java 25, the database URL, local PostgreSQL authentication, and both distinct demo passwords. M3's demo profile requires the database name `lms_m3_demo`. |
| Browser cannot reach the server | Confirm the backend port and `NEXT_PUBLIC_API_URL`. Restart Next.js after changing its public environment variables. The demo accepts frontend origins on port 3000 at localhost or 127.0.0.1. |
| 401 | Enter the password for the selected demo role or supply a valid M1 access token outside demo mode. |
| 403 or 404 | Check the role, printed course ID, course publication, ownership, and active enrollment. |
| 409 when saving a position | Refresh the editor and choose a free position. Inactive siblings still occupy their positions. Use the move buttons to swap active siblings. |
| MongoDB monitor reports connection refused | The shared application starts a Mongo client. If nothing is listening locally, it logs a refusal. M3 persists to PostgreSQL and its tested flows can continue. |
| API reports 503 outside the demo | Confirm the normal M1/JWT profile is active and the `MonolithContentAccess` bean is available. |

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
| `ContentPermissions` and `ContentAccess` | Apply ownership, publication, and enrollment checks. `MonolithContentAccess` reads course ownership/status and existing eligible enrollments from the shared tables. The default identity resolver reads the verified numeric JWT subject supplied by Spring Security. |
| `ContentService` | Manages curriculum and filters learner content. Reordering locks siblings and moves active rows through temporary unused positions before assigning their final slots. Both writes commit or roll back together. Inactive rows retain their positions. |
| `ProgressService` | Updates progress in a transaction. Retries keep the original timestamps and cannot reverse completion. The summary counts active required lessons in active modules. Zero required lessons means there is no required content left. |
| `ContentResponses` | Converts entities to response records and represents missing progress as `NOT_STARTED`. |
| `MonolithContentAccess` | Resolves trainer ownership, publication status, active state, and existing eligible enrollments from the shared M2/M4 tables in normal JWT mode. |
| `DemoContentAccess`, `DemoContentSecurity`, `DemoOpenApi` | Supply fixture-based access, two local accounts, and matching Swagger auth. They require the development and M3 demo profiles and are disabled in stage and production. The demo server binds to loopback. |

### Frontend components to know

| Component or file | What it does |
| --- | --- |
| `ActionButton` | An atom that gives standard buttons consistent interaction and focus styles. |
| `Field`, `OrderControls`, `LessonBody` | Molecules for labeled form fields, sibling move controls, and content/resource rendering. URL links are checked before they become clickable. |
| `ContentWorkspace` | Opens a course for the authenticated role in normal mode. Temporary credentials are used only by the isolated demo mode. The API enforces access in both modes. |
| `ContentShell` | Reuses the authenticated app navigation and shared design tokens; the isolated demo has its own entry header. |
| `TrainerEditor` and `EditorForm` | Present modules, lessons and resources, gather form values, and refresh from PostgreSQL-backed APIs after a write. The first proposed position is one past all occupied positions. |
| `LearnerCourse` | Chooses an in-progress lesson on entry when available, displays required and optional statuses, and refreshes the progress summary after a write. |
| `contentApi.ts` and `types.ts` | Send typed requests through the team's existing Axios instance and describe the request and response shapes. |

## API reference

All paths below are relative to `/api/v1/courses/{courseId}/content`. IDs and positions are positive integers. Normal app requests use `Authorization: Bearer <M1 access token>` from the shared frontend API client. In the local demo, use the HTTP Basic credentials for the selected role. `Owner` includes an admin and the owning trainer. `Learner` means the authenticated learner must meet the enrollment policy for a published, active course.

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

Errors include 400 for invalid input, 401 for missing or invalid authentication, 403 for denied access, 404 for an absent or out-of-scope ID, 409 for a conflicting change, and 503 when the production access adapter is unavailable.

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

For the live Cypress workflow, start the seeded demo and frontend first. Set the three Cypress variables locally using the same demo passwords. The live spec skips when those variables are absent.

```sh
export CYPRESS_m3CourseId=your_printed_course_id
export CYPRESS_m3TrainerPassword="$M3_DEMO_TRAINER_PASSWORD"
export CYPRESS_m3LearnerPassword="$M3_DEMO_LEARNER_PASSWORD"
cd frontend
npx cypress run
```

## Team integration status

- **M1:** Integrated. The frontend uses the shared session and JWT API client; the backend resolver accepts the verified numeric subject from M1's converter.
- **M2:** Integrated. `MonolithContentAccess` reads course owner, active state, and publication status from the existing tables. `AVAILABLE` is the current published status; `PUBLISHED` is accepted for legacy/demo records.
- **M4:** Enrollment creation and its API remain unavailable in this repository. M3 reads existing `ACTIVE` or `COMPLETED` enrollment rows; enrollment/assessment completion and any cross-module completion contract remain M4 responsibilities.
- **M5 and M6:** Agree on completion read contracts or events if reviews and notifications need M3 data. The demo does not write review or notification data.
- **Resource policy:** Resource metadata can be created and edited. `lesson_resource` has no soft-delete flag, so resource removal needs a team-approved policy. Video lessons open their linked video. Uploading, streaming, and transcoding are outside this implementation.
- **Scale:** Curriculum reads use straightforward queries per module and lesson. If large courses warrant it, measure and batch those reads. Concurrent position conflicts are resolved by PostgreSQL constraints and reported as 409.
