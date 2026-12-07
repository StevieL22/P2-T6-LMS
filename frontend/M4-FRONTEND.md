# M4 enrolment and assessment integration

M4 screens are part of the authenticated Next.js application and use M1's shared
authentication context and Axios client. Live mode is the default:

```powershell
cd frontend
copy .env.example .env.local
npm install
npm run dev
```

Set `NEXT_PUBLIC_M4_MOCK=true` only when intentionally running isolated M4 UI
tests. Mock mode uses in-memory sample records and is not an integration test.
For live testing, start the Spring Boot backend and sign in through `/auth` with
a real account. M1 stores the JWT in session storage and the shared API client
attaches it to authenticated requests.

## Routes

All routes below are protected by the shared authenticated layout.

| Route | Capability |
| --- | --- |
| `/courses/[courseId]` | M2 course details, learner enrolment, trainer/admin enrolment list, and learning/assessment links |
| `/enrolments` | Learner enrolments |
| `/enrolments/[enrolmentId]` | Enrolment details |
| `/courses/[courseId]/assessments` | Course assessments |
| `/courses/[courseId]/assessments/new` | Trainer/admin assessment builder |
| `/assessments/[assessmentId]` | Take an assessment or preview it as course manager |
| `/assessments/[assessmentId]/attempts` | Learner attempt history |
| `/attempts/[attemptId]` | Assessment attempt result |

M4 API requests use `/api/v1` through `src/services/m4Api.ts`; M2 course
details use the existing `/api/courses/{id}` endpoint. Role authorization is
enforced by the backend, with client-side route restrictions matching the
authenticated role.
