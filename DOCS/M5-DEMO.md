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
# 1) start the app once so Flyway creates/updates the tables (dev profile, see M5-COMMIT-QUEUE "Needs Bhavik" #2)
# 2) load the demo data (safe to run again - it removes only its own rows, ids 9001-9299):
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

> M1 keeps the token in memory only: **don't reload the page** during the demo - use the links/buttons.
> If you do reload, you are simply signed out: sign in again on the card.

## 3. Demo logins (password for all: `ReviewDemo2026!`)

| Who | Email | Role | Has |
|---|---|---|---|
| Leo Learner | `leo.learner@m5.demo` | LEARNER | Java Fundamentals + React Basics **COMPLETED**, Spring Boot APIs **ACTIVE** |
| Mia Moreno | `mia.learner@m5.demo` | LEARNER | approved 5-star review of Java (already public) |
| Noah Nguyen | `noah.learner@m5.demo` | LEARNER | pending reviews: Java (3 stars), Spring (spam) |
| Ada Admin | `ada.admin@m5.demo` | ADMIN | moderation queue (3 pending at start) |
| Tara Trainer | `tara.trainer@m5.demo` | TRAINER | owns Java Fundamentals + Spring Boot APIs |
| Omar Okafor | `omar.trainer@m5.demo` | TRAINER | owns React Basics (Tara must NOT see it) |

M1's front-end "demo accounts" (`demo.*@team6lms.local`) have no JWT, so they cannot call the API; the
review pages say so and ask for a real login.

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
Screenshots: `frontend/cypress/screenshots/review-demo-flow.cy.ts/01-...png` to `12-...png`; videos in `frontend/cypress/videos/`.

## 7. Questions evaluators may ask
- *Where does the role come from?* From M1's JWT (`role` claim), re-read from the database by M1's
  `LmsJwtAuthenticationConverter` on every request - the frontend role is only for showing the right screen.
- *401 vs 403?* 401 = no/invalid token (who are you?). 403 = valid token but not allowed (wrong role, not your
  enrolment, course not completed, not your course).
- *Why can't a learner review twice?* `UNIQUE(enrollment_id)` in the database (V1) + a service check -> 409.
- *Why does the review list load fast?* One call, `GET /api/v1/reviews/eligible`, joins the learner's enrolments
  with course + trainer names and their review state.
