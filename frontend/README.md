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
- `/admin` and `/admin/reports` — administrator dashboard and M6 reports.
- `/trainer` and `/trainer/courses` — trainer dashboard and M2 course
  management.
- `/learner` — learner dashboard.
- `/courses` — course browsing for authenticated users.
- `/content` — role-aware entry to the M3 workspaces.
- `/trainer/courses/{courseId}/content` — trainer/admin M3 curriculum editor.
- `/learn/courses/{courseId}` — learner M3 content and progress; requires an
  eligible backend enrollment.
- `/notifications` and `/profile` — authenticated account functionality.

The shared authenticated navigation only displays links applicable to the
current role. The bearer token is kept in tab-scoped session storage, restored
and verified through `/api/v1/users/me` after refresh, and removed on logout or
a `401` response.

The M3 workspaces use the same session and API client in the normal app. The
`NEXT_PUBLIC_M3_DEMO=true` option enables the isolated development demo's
separate HTTP Basic credentials; it is not required for normal M1/JWT use.

## Local test accounts and pending integrations

No seeded demo credentials are defined in this repository. Use a valid account
already provisioned in the backend, or register an account; registration
creates a learner. Trainer/admin journeys require backend-provisioned accounts
with those roles.

The backend currently exposes course list/create/update endpoints but no course
enrollment endpoint or category-list endpoint. The course browser therefore
allows selection but does not submit enrollment, and the trainer form accepts
a category ID directly. Learners can open M3 content only when an eligible
enrollment already exists; the frontend does not simulate enrollment or
category lookup.
