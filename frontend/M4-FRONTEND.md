# M4 frontend: Student Management (Enrolment & Assessment)

Only the M4 screens are real. Home (`/`) and sign-in (`/login`) are bare placeholders for M1.

## Install and run (Windows PowerShell)

1. Unzip `frontend-m4.zip` and copy the `frontend` folder over your repo's `frontend` folder (or open it on its own).
2. In a terminal:

```powershell
cd frontend
copy .env.example .env.local
npm install
npm run dev
```

3. Open http://localhost:3000 and click **Course 1: enrol and assessments**.

If `npm install` fails while downloading Cypress, run `$env:CYPRESS_INSTALL_BINARY=0` first, then `npm install` again.

### Demo mode vs. real backend

`.env.local` starts with `NEXT_PUBLIC_M4_MOCK=true`: every screen works with sample data (course 1 "Java Fundamentals", quiz 77 from the design doc) and no backend or login is needed. Data resets when you close the tab.

To use the real backend (full steps and a demo checklist: `backend/docs/M4-live-demo.md`):

1. In `.env.local` set `NEXT_PUBLIC_M4_MOCK=false` and restart `npm run dev`.
2. Start the backend on port 8080. The frontend forwards `/api/*` to `BACKEND_URL`, so no CORS setup is needed.
3. Sign in at `/login`:
   - **Before M1's login exists:** run the backend with `$env:SPRING_PROFILES_ACTIVE="dev,m4demo"`, load `backend/docs/demo/m4-demo-seed.sql`, set `NEXT_PUBLIC_M4_DEMO_LOGIN=true` and `NEXT_PUBLIC_M4_DEMO_COURSE_ID=9001`, then use the **Demo sign-in** buttons (learner, trainer, admin).
   - **After M1's login exists:** paste a JWT from M1's login and press **Save token** (or replace the stub with M1's login page).

The token is stored in `localStorage` under `accessToken` and sent as `Authorization: Bearer`. An expired token is not sent, and any 401 shows a **Sign in** link. M4's backend reads the user id from the `userId` claim (or `sub`) and roles from the token's authorities (LEARNER, TRAINER, ADMIN).

## Role switching for demos

The sign-in page (`/login`) takes a role name as well as a JWT. Type `LEARNER`, `TRAINER` or `ADMIN` (any case) and press **Sign in**. Every screen also has a **Viewing as: Admin / Trainer / Learner** switch at the top right. **ADMIN is the default.**

- **Sample-data mode** (`NEXT_PUBLIC_M4_MOCK=true`): switches the pretend role. The sample data follows the same role rules as the backend.
- **Live demo mode** (`NEXT_PUBLIC_M4_MOCK=false`, `NEXT_PUBLIC_M4_DEMO_LOGIN=true`, backend on `dev,m4demo`): fetches a token for that role's seeded user (trainer 9001, learner 9002, admin 9003). With no token, the screens sign in as ADMIN automatically.

What each role sees:

| Role | Course page | Course assessments | Quiz page | My enrolments |
| --- | --- | --- | --- | --- |
| ADMIN / TRAINER | **Enrolled learners** table, each row opens the enrolment | All quizzes incl. drafts, **New assessment**, **Publish**, **Preview with answers** | Read-only preview with correct answers marked | Empty ("Only learners have enrolments") |
| LEARNER | **Enrol** button | Published quizzes only, **Take quiz**, **My attempts** | Cover sheet, then take the quiz | Their enrolments |

The role switch is demo scaffolding. It hides itself when neither demo setting is on, so it disappears once M1's login is in.

## Screens

| Route | Screen | Endpoints |
| --- | --- | --- |
| `/courses/[courseId]` | Course page stub: **Enrol** button for learners ("already enrolled" if you are); **Enrolled learners** table for trainers and admins | `GET /enrolments/me`, `POST /courses/{id}/enrolments`, `GET /courses/{id}/enrolments` |
| `/enrolments` | My enrolments, paged | `GET /enrolments/me?page=&size=` |
| `/enrolments/[enrolmentId]` | Enrolment detail | `GET /enrolments/{id}` |
| `/courses/[courseId]/assessments` | Course quizzes; trainers see drafts and **Publish** | `GET /courses/{id}/assessments`, `PATCH /assessments/{id}/publish` |
| `/courses/[courseId]/assessments/new` | Trainer quiz builder (single choice / true-false, 2–6 options, one correct) | `POST /courses/{id}/assessments` |
| `/assessments/[assessmentId]` | Take quiz: intro, attempts left, countdown timer, auto-submit at 0:00 | `GET /assessments/{id}`, `GET /assessments/{id}/attempts/me`, `POST /assessments/{id}/attempts` |
| `/attempts/[attemptId]` | Result: score, pass/fail, per-question breakdown | `GET /attempts/{id}`, `GET /assessments/{id}` |
| `/assessments/[assessmentId]/attempts` | Attempt history and best score | `GET /assessments/{id}/attempts/me` |

Error codes from the backend (`ENROLMENT_DUPLICATE`, `NOT_ENROLLED`, `MAX_ATTEMPTS_REACHED`, `INVALID_STATUS_TRANSITION`, ...) are shown using the backend's message.

## Files

- `src/services/m4Api.ts`: all 10 M4 API calls in one place, plus token and role helpers
- `src/services/m4Types.ts`: TypeScript copies of the backend DTOs
- `src/services/m4Mock.ts`: the demo-mode sample backend
- `src/services/m4Errors.ts`: error type carrying the backend's error code
- `src/features/enrolments/`: `EnrolButton` (reusable on M2's course page), `CoursePage`, `CourseEnrolments`, `MyEnrolments`, `EnrolmentDetail`
- `src/features/assessments/`: `CourseAssessments`, `CreateAssessmentForm`, `TakeAssessment`, `QuizForm`, `AttemptResult`, `AttemptHistory`
- `src/features/auth/LoginStub.tsx`: placeholder sign-in (paste a JWT)
- `src/components/m4/Ui.tsx`, `src/hooks/`: small shared UI pieces and hooks
- `src/app/...`: one `page.tsx` per route above
- `src/tests/m4/m4.test.tsx`: sample-data mode tests
- `src/tests/m4/m4-live.test.tsx`: real-backend mode tests (token handling, demo sign-in, 401)
- Changed: `src/app/page.tsx` (placeholder links), `next.config.ts` (forwards `/api/*` to the backend)

## Checks

`npm run build`, `npm run lint` and `npm test` (23 tests) all pass.
