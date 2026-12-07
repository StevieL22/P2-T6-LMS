# Team 6 LMS frontend

The frontend uses the Next.js App Router in `src/app`. Run commands from this
directory:

```bash
npm run dev
npm run build
npx tsc --noEmit
npm run lint
npm test
```

Set `NEXT_PUBLIC_API_URL` to the backend origin in `.env.local`; the default is
`http://localhost:8080`. `NEXT_PUBLIC_USE_MOCKS` defaults to `false`. The M6
notification and reporting test fixtures are only used when mock mode is
explicitly enabled; authentication and courses always use the backend.

## Routes and roles

- `/auth` — login and registration. Public registration is assigned the
  `LEARNER` role by the backend.
- `/register` — registration view of the shared authentication page.
- `/admin` and `/admin/reports` — administrator dashboard and M6 reports.
- `/trainer` redirects to `/trainer/courses`, the trainer's assigned courses
  and M2 course-management page.
- `/learner` redirects to `/learner/learning`, the learner's enrolled courses,
  M3 progress, and course content.
- `/courses` — authenticated course catalogue; course detail pages expose
  enrolment and assessment actions.
- `/enrolments`, `/assessments`, and `/attempts` — M4 enrolment, assessment,
  and attempt flows.
- `/content` — role-aware entry to the M3 workspaces.
- `/trainer/courses/{courseId}/content` — trainer/admin M3 curriculum editor.
- `/learn/courses/{courseId}` — learner M3 content and progress; requires an
  eligible backend enrollment.
- `/notifications` and `/profile` — authenticated account functionality.
- `/reviews` — M5 learner reviews; trainer and admin links are role-specific.

The shared authenticated navigation only displays links applicable to the
current role. The bearer token is kept in tab-scoped session storage, restored
and verified through `/api/v1/users/me` after refresh, and removed on logout or
a `401` response.

The M3 workspaces use the shared M1 session and bearer-authenticated API
client. Trainers can open their content editor from **My Courses** or
**Learning content**. The learner **My Learning** list requires the M4
enrolment API and includes course information and completion status from M2/M4.

## Local accounts and API configuration

Use a valid account
already provisioned in the backend, or register an account; registration
creates a learner. Trainer/admin journeys require backend-provisioned accounts
with those roles.

The shared Axios client attaches M1's session JWT to backend requests.
`BACKEND_URL` configures the Next.js `/api/*` rewrite, and
`NEXT_PUBLIC_API_URL` may be set to the backend origin for direct requests.
M4 uses the backend by default; `NEXT_PUBLIC_M4_MOCK=true` is reserved for
isolated UI tests and does not replace live integration testing.

Course categories are available at `/api/categories`. M4 provides enrolment
and assessment APIs; learner access to course content requires an active or
completed enrolment. Backend role and course-ownership checks remain
authoritative.
