# M5 Reviews - live demo guide

Real backend, real M1 logins (a new JWT per login), no role toggle: changing role = **Log out** + sign in.
Everything below was run end to end by Cypress (`cypress/e2e/reviews/review-demo-flow.cy.ts`, 7/7 passing).

## 1. Start the backend (pick one)

**A. One command, no database password (recommended for the demo)** - real app on in-memory H2:
```powershell
powershell -ExecutionPolicy Bypass -File DOCS\scripts\m5-demo-h2.ps1
```
Wait for `Started LmsApplication`. Data resets every time you restart it.

**B. Your PostgreSQL database** (Flyway migrations + `validate`):
```powershell
# 1) start the app once so Flyway creates/updates the tables (dev profile; on a database that already ran V6_x see M5-INTEGRATION-NOTES section 7)
# 2) load the demo data (safe to run again - it removes only its own rows, ids 9001-9399):
& "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d lms -f DOCS/m5-demo/m5-demo-seed.sql
```

## 2. Start the frontend in real mode
`frontend/.env.development` (shared file) says `NEXT_PUBLIC_USE_MOCKS=true`. Override it for this terminal only -
a variable already set in the process wins over the .env file. Stop any other `npm run dev` first.
```powershell
cd frontend
$env:NEXT_PUBLIC_USE_MOCKS = "false"; npm run dev
```
Open **http://localhost:3000/reviews**.

> develop's AuthContext keeps the token in sessionStorage, so a reload keeps you signed in. "Log out" (in develop's
> shared header) goes to `/auth`; open http://localhost:3000/reviews again for the next login.

## 3. Demo logins (password for all: `ReviewDemo2026!`)

| Who | Email | Role | Has |
|---|---|---|---|
| Leo Learner | `leo.learner@m5.demo` | LEARNER | Java Fundamentals + React Basics **COMPLETED**, Spring Boot APIs **ACTIVE** |
| Mia Moreno | `mia.learner@m5.demo` | LEARNER | approved 5-star review of Java (already public) |
| Noah Nguyen | `noah.learner@m5.demo` | LEARNER | pending reviews: Java (3 stars), Spring (spam) |
| Ada Admin | `ada.admin@m5.demo` | ADMIN | moderation queue (3 pending at start) |
| Tara Trainer | `tara.trainer@m5.demo` | TRAINER | owns Java Fundamentals + Spring Boot APIs |
| Omar Okafor | `omar.trainer@m5.demo` | TRAINER | owns React Basics (Tara must NOT see it); teaching feedback 2.7 -> **Needs attention** |
| Pia Patel | `pia.learner@m5.demo` | LEARNER | Java **ACTIVE** (answered Tara's first feedback request) |
| Raj Rao | `raj.learner@m5.demo` | LEARNER | Java **COMPLETED**, React **ACTIVE** (answered both closed feedback requests) |

Trainer feedback seed (ids 9301-9363): request **9301** Tara / Java CLOSED with 4 answers (overall 5,4,4,4 = 4.25, shown
**4.3**); **9302** Tara / Java OPEN, no answers yet; **9303** Omar / React CLOSED with 3 answers (3,2,3 = 2.67, shown **2.7**).

## 4. Demo script (about 5 minutes)

1. **Learner writes a review** - http://localhost:3000/reviews, sign in as **leo.learner@m5.demo**.
   - "Courses you can review": Java Fundamentals and React Basics (trainer + completed date). No IDs, no dropdowns.
   - "Still in progress": Spring Boot APIs is greyed out - *"Finish the course to leave a review"* (that's the 403
     rule explained before the learner even tries).
   - Click **Write a review** on Java Fundamentals -> the form already shows the course. Submit is disabled until
     you pick stars. Pick **4 stars** (hover + keyboard arrows work), write a comment (character counter), **Submit**.
   - Back on the list: *"Thanks! Your review of Java Fundamentals is pending approval."*; the card moved to
     "Already reviewed" with a **Pending** badge (Edit / Delete available).
   - Optional: open http://localhost:3000/reviews/new?enrolmentId=9201 (deep link for M2/M4) -> *"You have already
     reviewed Java Fundamentals."* (backend would answer 409 DUPLICATE_REVIEW).
   - **Log out**.
2. **Learner cannot moderate** - sign in as Leo on http://localhost:3000/reviews/moderation ->
   *"Your role cannot open this page."* (the API answers 403 ACCESS_DENIED; with no token 401 UNAUTHENTICATED). Log out.
3. **Admin moderates** - sign in as **ada.admin@m5.demo** (lands on Moderation). Stat cards: Pending 4.
   - Leo's Java review -> **Approve** -> "Approved Leo L.'s review of Java Fundamentals."
   - Noah's Spring Boot APIs spam -> **Reject** -> reason *"Advertising is not allowed in reviews."* -> Confirm.
   - Filter **Rejected** shows the reason. (M6 saved a notification for both learners after each commit.) **Log out**.
4. **Course page** - http://localhost:3000/reviews/course/9101 (public, no login): average **4.5**, **2 reviews**,
   bars 5 star: 1 / 4 star: 1, Leo's review listed; sort Newest / Highest / Lowest.
5. **Trainer** - http://localhost:3000/reviews (sign in as **tara.trainer@m5.demo**): "Feedback on my courses" shows
   Java Fundamentals (4.5, 2 reviews) and Spring Boot APIs - **not** React Basics. Click Java for the details.
   Then try http://localhost:3000/reviews/trainer/9103 -> *"You can only see feedback for your own courses."* (403 NOT_COURSE_TRAINER).
6. Optional: sign in as **noah.learner@m5.demo** -> "Already reviewed" shows Spring Boot APIs **Rejected** with the reason.

## 4b. Private Trainer Feedback (about 3 minutes)

The idea: learners rate their trainer's **teaching** (not the course) when the trainer asks. Trainers see only their own
results, **anonymously and only from 3 answers**; admins can read everything (with names) but cannot change it; nothing is public.

1. **Trainer asks** - sign in as **tara.trainer@m5.demo**, menu **My teaching feedback** (http://localhost:3000/reviews/teaching).
   - "Ask your learners": Java Fundamentals already has an open request (**Close request** button); Spring Boot APIs has
     **Request feedback** -> optional message (counter /500) and optional close date -> **Send request** ->
     *"Feedback requested for Spring Boot APIs. Its learners have been notified."* (M6 saved one notification per learner.)
   - "Results": request 9301 shows **4.3**, "4 responses", bars for Clarity / Pace / Helpfulness / Engagement and three
     anonymous comments - no names, no dates per answer. Request 9302: *"Waiting for more responses (0/3)"*. Log out.
2. **Learner answers** - sign in as **leo.learner@m5.demo** -> the Reviews home now has **Feedback requests** cards.
   **Give feedback** on Java Fundamentals -> Overall stars are required (Send is disabled until picked), four optional
   categories, optional comment (counter /1000) -> **Send feedback** -> *"Thanks, your feedback is anonymous to your trainer."*
   The card now says "Answered - thank you" (a second answer -> 409 DUPLICATE_FEEDBACK).
   - Try http://localhost:3000/reviews/teaching and http://localhost:3000/reviews/insights -> *"Your role cannot open this page."*
     (API: 403 ACCESS_DENIED; no token: 401). Log out.
3. **Trainer again** - Tara: request 9302 now says *"Waiting for more responses (1/3)"* - one answer is never shown,
   so Tara cannot guess it was Leo.
4. **Admin insights** - sign in as **ada.admin@m5.demo**, menu **Trainer insights**: one row per trainer with responses,
   overall + category averages, last request date, trend vs the previous request, and Omar first with a red
   **Needs attention** badge (overall below 3.0 with 3+ answers). Filters: course, from/to dates, **Flagged only**.
   Click **Omar Okafor** -> every request and every answer **with the learner's name and e-mail**. Read-only: no edit/delete.

## 5. Backup: mock mode (no backend)
`npm run dev` with the normal `.env.development` (`NEXT_PUBLIC_USE_MOCKS=true`). A **Demo data** banner appears with
**View as Learner | Trainer | Admin** and **Reset demo data**. Same people, courses and rules as the seed; state is kept
in sessionStorage across pages and role switches. The View-as toggle exists only in mock mode.

## 6. Automated proof
```powershell
cd frontend
# real mode: backend from step 1A (fresh) + frontend from step 2 running
npx cypress run --spec "cypress/e2e/reviews/**" --config video=true
# mock mode: normal npm run dev
npx cypress run --spec "cypress/e2e/reviews/**" --expose M5_MODE=mock --config video=true
```
Screenshots: `frontend/cypress/screenshots/review-demo-flow.cy.ts/01-...png` to `12-...png` and
`review-trainer-feedback.cy.ts/tf-01-...png` to `tf-06-...png`; videos in `frontend/cypress/videos/`.
Run the real specs against a **freshly seeded** backend (they build on each other and change data).

## 6b. Postman (API tests)
Files: `DOCS/postman/M5-Reviews.postman_collection.json` (73 requests, 150 assertions) and
`DOCS/postman/M5-local.postman_environment.json` (`baseUrl` = http://localhost:8080, demo password).

1. Start a **fresh** H2 demo backend (step 1A). The collection writes data (a review, an answer, a request), so
   restart the backend before running it again.
2. Postman -> **Import** both files -> select the environment **M5 local (H2 demo backend)**.
3. Right-click the collection -> **Run collection** -> keep the order -> **Run**. Everything should be green.

Folders, in run order: **0 Auth** (M1 login for Leo / Tara / Ada, tokens saved in collection variables),
**1 Reviews - Public**, **2 Reviews - Learner**, **3 Reviews - Admin moderation**, **4 Reviews - Public after
moderation**, **5 Reviews - Trainer**, **6 Trainer Feedback - Trainer**, **7 Trainer Feedback - Learner**,
**8 Trainer Feedback - Admin**. Each request checks the status code and key fields; error requests also check the
`code` and the eight fields of the M5 error JSON. Negative cases include no token -> 401, wrong role -> 403,
not the owner -> 403, duplicate review / answer / open request -> 409, rating 6 and short comment -> 400.

Command line (no install into the project):
```powershell
npx newman run DOCS/postman/M5-Reviews.postman_collection.json -e DOCS/postman/M5-local.postman_environment.json
# backend on another port:  add  --env-var baseUrl=http://localhost:8081
```

## 7. Questions evaluators may ask
- *Where does the role come from?* From M1's JWT (`role` claim), re-read from the database by M1's
  `LmsJwtAuthenticationConverter` on every request - the frontend role is only for showing the right screen.
- *401 vs 403?* 401 = no/invalid token (who are you?). 403 = valid token but not allowed (wrong role, not your
  enrolment, course not completed, not your course).
- *Why can't a learner review twice?* `UNIQUE(enrollment_id)` in the database (V1) + a service check -> 409.
- *Why does the review list load fast?* One call, `GET /api/v1/reviews/eligible`, joins the learner's enrolments
  with course + trainer names and their review state.
- *How is trainer feedback anonymous?* Trainer/learner DTOs have no learner id/name/e-mail field at all (a reflection
  test fails if someone adds one); results appear only from 3 answers; comments are sorted alphabetically without dates.
  Only the admin endpoints (ADMIN role in the M5 security chain) join the learner names.
- *Why one open request per course?* A partial unique index (`WHERE status = 'OPEN'`) in V5_2 plus a service check -> 409.
- *How is "Needs attention" decided?* Overall average below 3.0 with at least 3 answers (same 3-answer rule as the trainer view).
