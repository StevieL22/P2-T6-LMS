# M5 - Reviews & Learner Feedback: Requirements

Module M5 has two features:

- **Course Reviews** - learners rate and review a course they completed; admins moderate; approved reviews and a
  rating summary are public; trainers see the feedback on their own courses.
- **Trainer Feedback (private)** - a trainer asks the learners of one of their courses to rate their *teaching*;
  learners answer once; the trainer sees anonymous results (from 3 answers); admins read everything, read-only.

Related documents: [M5-DIAGRAMS.md](M5-DIAGRAMS.md) (UML, ERD, sequences), [M5-DEMO.md](M5-DEMO.md) (demo + Postman),
[M5-INTEGRATION-NOTES.md](M5-INTEGRATION-NOTES.md) (contracts with M1, M2, M4, M6).

## Roles

| Role | Comes from | Uses M5 for |
|---|---|---|
| LEARNER | M1 JWT (`role` claim, re-read from the database on each request) | write/edit/delete own reviews, answer trainer feedback requests |
| TRAINER | M1 JWT | read reviews of own courses, request and read anonymous teaching feedback |
| ADMIN | M1 JWT | moderate reviews, read trainer insights |
| Anonymous | no token | read approved course reviews and the rating summary |

## ID numbering

FR-M5-01..12 cover Course Reviews and FR-M5-20..27 cover Trainer Feedback. IDs 13-19 are not used, so the two
features keep separate ranges. The IDs are also referenced in the Javadoc of the services and their tests.

---

## 1. Functional requirements - Course Reviews

### FR-M5-01 Courses I can review
**Role:** LEARNER - **Story:** As a learner, I want to see which of my courses I can review, so that I don't have to
look up enrolment IDs.

Acceptance criteria:
1. `GET /api/v1/reviews/eligible` returns the learner's enrolments with course name, trainer name ("First L."),
   enrolment status, completion date, `canReview` and the current `reviewStatus` (if a review exists).
2. `canReview` is `true` only for a `COMPLETED` enrolment without an active review.
3. `ACTIVE` enrolments are listed with `canReview = false` (shown greyed out: "Finish the course to leave a review");
   `CANCELLED` enrolments are left out. Completed enrolments are listed first.
4. Other roles get 403.

### FR-M5-02 Submit a review
**Role:** LEARNER - **Story:** As a learner who completed a course, I want to rate it 1-5 stars with a comment, so that
other learners can benefit from my experience.

Acceptance criteria:
1. `POST /api/v1/enrolments/{enrolmentId}/reviews` with `{ "rating": 1-5, "comment": 10-1000 chars }` returns **201**
   with the review in status **PENDING**; course and learner are copied from the enrolment.
2. Unknown enrolment -> **404** `ENROLMENT_NOT_FOUND`.
3. Someone else's enrolment -> **403** `NOT_ENROLMENT_OWNER`; enrolment not `COMPLETED` -> **403** `ENROLMENT_NOT_COMPLETED`.
4. Rating outside 1-5 or comment outside 10-1000 characters (after trimming) -> **400** `VALIDATION_FAILED`
   (the service repeats the check: `INVALID_RATING`, `INVALID_COMMENT`).
5. A `ReviewSubmittedEvent` is published (`resubmitted = false`).
6. The frontend form has clickable stars (mouse + keyboard), a character counter, and Submit stays disabled until a
   rating is chosen.

### FR-M5-03 One review per enrolment
**Role:** LEARNER - **Story:** As the platform, I want at most one review per enrolment, so that ratings cannot be inflated.

Acceptance criteria:
1. A second review for the same enrolment -> **409** `DUPLICATE_REVIEW` (service check + `UNIQUE(enrollment_id)` in the
   database; a race on the constraint is also 409).
2. If the learner deleted their review earlier, writing again reuses the same row (back to PENDING).
3. The frontend shows "You have already reviewed ..." instead of the form.

### FR-M5-04 Edit own review
**Role:** LEARNER - **Story:** As a learner, I want to edit my review, so that I can correct or update it.

Acceptance criteria:
1. `PUT /api/v1/reviews/{reviewId}` (same body rules as FR-M5-02) returns **200**; the review goes back to **PENDING**,
   moderation data and any rejection reason are cleared.
2. Another learner's review -> **403** `NOT_REVIEW_OWNER`; other roles (also ADMIN) -> **403** `ACCESS_DENIED`.
3. Unknown or deleted review -> **404** `REVIEW_NOT_FOUND`.
4. A `ReviewSubmittedEvent` with `resubmitted = true` is published.

### FR-M5-05 Delete a review (soft delete)
**Role:** LEARNER (own review) or ADMIN (any review) - **Story:** As a learner, I want to remove my review.

Acceptance criteria:
1. `DELETE /api/v1/reviews/{reviewId}` returns **204** and sets `is_active = false` (the row is kept).
2. Deleted reviews disappear from every list and summary; deleting again -> **404**.
3. Another learner -> **403** `NOT_REVIEW_OWNER`; TRAINER -> **403** `ACCESS_DENIED`.

### FR-M5-06 My reviews
**Role:** LEARNER - **Story:** As a learner, I want to see my reviews and their moderation status.

Acceptance criteria:
1. `GET /api/v1/reviews/me` returns the learner's active reviews, newest first, with course name, status
   (PENDING / APPROVED / REJECTED) and the admin's rejection reason.
2. The "Already reviewed" cards show a status badge and Edit / Delete actions.

### FR-M5-07 Public course reviews and rating summary
**Role:** anyone (no login) - **Story:** As a visitor, I want to see what learners think of a course before enrolling.

Acceptance criteria:
1. `GET /api/v1/courses/{courseId}/reviews?sort=newest|highest|lowest&page=0&size=10` returns only **APPROVED**,
   active reviews; reviewer shown as "First L." with no learner or enrolment IDs.
2. Default sort newest, page size 1-50; unknown sort -> **400** `INVALID_SORT`; bad paging -> **400** `INVALID_PAGE`.
3. `GET /api/v1/courses/{courseId}/rating-summary` returns average (1 decimal), review count and a 1-5 star
   breakdown (zero counts included); a course without reviews has average 0.
4. Unknown course -> **404** `COURSE_NOT_FOUND`. No token needed; a token is accepted.
5. Page `/reviews/course/[courseId]` (linked from M2/M4) shows the big average, star bars, the list, sort and pagination.

### FR-M5-08 Moderation queue and statistics
**Role:** ADMIN - **Story:** As an admin, I want a queue of reviews to check, so that nothing inappropriate is published.

Acceptance criteria:
1. `GET /api/v1/reviews/moderation?status=PENDING|APPROVED|REJECTED|ALL&page&size` returns active reviews, oldest
   first; default status PENDING; unknown status -> **400** `INVALID_STATUS`.
2. `GET /api/v1/reviews/moderation/stats` returns `pending`, `approved`, `rejected`, `total`.
3. LEARNER / TRAINER -> **403** `ACCESS_DENIED`; no token -> **401** `UNAUTHENTICATED`.
4. The moderation page shows stat cards, a status filter and the queue.

### FR-M5-09 Approve a review
**Role:** ADMIN - Acceptance criteria:
1. `PATCH /api/v1/reviews/{reviewId}/approve` -> **200**, status APPROVED, `moderated_by` / `moderated_at` set.
2. Works on PENDING or REJECTED reviews (clears the reason); approving an approved review -> **409**
   `INVALID_STATUS_TRANSITION`; unknown -> **404**.
3. The review now appears on the course page and counts in the rating summary.
4. A `ReviewModeratedEvent` is published; M6 stores a "Your review was approved" notification for the learner.

### FR-M5-10 Reject a review with a reason
**Role:** ADMIN - Acceptance criteria:
1. `PATCH /api/v1/reviews/{reviewId}/reject` with `{ "reason": 5-500 chars }` -> **200**, status REJECTED.
2. Missing/short reason -> **400** `VALIDATION_FAILED`; rejecting twice -> **409**; an APPROVED review may be rejected
   (taken down).
3. The learner sees the reason on "My reviews"; the database refuses a REJECTED row without a reason.
4. A `ReviewModeratedEvent` is published; M6 notifies the learner with the reason.

### FR-M5-11 Trainer view of course feedback
**Role:** TRAINER (own courses), ADMIN (all courses) - **Story:** As a trainer, I want to see ratings and reviews of
my courses, so that I can improve them.

Acceptance criteria:
1. `GET /api/v1/reviews/trainer/courses` returns one rating summary per active course the trainer owns (ADMIN: all).
2. `GET /api/v1/reviews/trainer/courses/{courseId}?sort&page&size` returns the summary plus approved reviews.
3. Another trainer's course -> **403** `NOT_COURSE_TRAINER`; LEARNER -> **403** `ACCESS_DENIED`.

### FR-M5-12 Review events for other modules
**Role:** system - **Story:** As the notifications module (M6), I want to be told about review changes without
calling M5.

Acceptance criteria:
1. `ReviewSubmittedEvent` (create/edit) and `ReviewModeratedEvent` (approve/reject) are Spring application events
   with a stable record shape (see M5-INTEGRATION-NOTES).
2. `ReviewNotificationBridge` turns `ReviewModeratedEvent` into M6's `NotificationEvent` (type `REVIEW_MODERATED`);
   M6 saves it after commit, so a rolled-back moderation sends nothing.

---

## 2. Functional requirements - Trainer Feedback (private)

### FR-M5-20 Request feedback on an own course
**Role:** TRAINER - **Story:** As a trainer, I want to ask the learners of my course how I teach, so that I can improve.

Acceptance criteria:
1. `GET /api/v1/trainer-feedback/trainer/courses` lists the trainer's active courses with their open request (if any).
2. `POST /api/v1/trainer-feedback/trainer/requests` with `{ courseId, message? (<= 500), closesAt? (future) }` -> **201**,
   status OPEN.
3. Another trainer's course -> **403** `NOT_COURSE_TRAINER`; unknown course -> **404**; past close date -> **400**
   `INVALID_CLOSE_DATE`; missing courseId -> **400** `VALIDATION_FAILED`.
4. Only **one OPEN request per course** -> **409** `FEEDBACK_REQUEST_ALREADY_OPEN` (service check + partial unique
   index `WHERE status = 'OPEN'`). An open request whose close date passed is closed first.
5. A `FeedbackRequestedEvent` lists the ACTIVE / COMPLETED learners; M6 sends each one a notification.

### FR-M5-21 Close a request
**Role:** TRAINER (owner) - Acceptance criteria:
1. `POST /api/v1/trainer-feedback/trainer/requests/{requestId}/close` -> **200**, status CLOSED, `closed_at` set.
2. A request is also treated as closed once its `closes_at` has passed.
3. Closing a closed/expired request -> **409** `FEEDBACK_REQUEST_CLOSED`; another trainer's request -> **403**
   `NOT_REQUEST_OWNER`.

### FR-M5-22 Anonymous results for the trainer
**Role:** TRAINER (owner) - **Story:** As a learner, I want my answer to be anonymous to the trainer, so that I can
be honest.

Acceptance criteria:
1. `GET /api/v1/trainer-feedback/trainer/requests` (all own requests, newest first) and
   `GET .../requests/{requestId}/results` return counts, category averages (1 decimal) and comments.
2. The trainer DTOs have **no field** for learner id, name or e-mail; comments are returned without dates, in
   alphabetical order (not answer order).
3. Another trainer's request -> **403** `NOT_REQUEST_OWNER`; unknown -> **404** `FEEDBACK_REQUEST_NOT_FOUND`.

### FR-M5-23 Three-response threshold
**Role:** TRAINER - Acceptance criteria:
1. Below **3** answers the trainer sees only `responseCount` and `minimumResponses = 3`; `resultsAvailable = false`,
   `averages = null`, `comments = []` ("Waiting for more responses (1/3)").
2. From 3 answers on, averages and comments are shown.

### FR-M5-24 Learner sees open requests
**Role:** LEARNER - Acceptance criteria:
1. `GET /api/v1/trainer-feedback/learner/requests` lists open requests of courses where the learner is ACTIVE or
   COMPLETED, with trainer name, message, close date and `answered`.
2. Closed or expired requests are not listed. Learners can never read results (no endpoint exists for it).

### FR-M5-25 Answer a request once
**Role:** LEARNER - Acceptance criteria:
1. `POST /api/v1/trainer-feedback/learner/requests/{requestId}/responses` with `overall` (required, 1-5), optional
   `clarity`, `pace`, `helpfulness`, `engagement` (1-5) and `comment` (<= 1000) -> **201** with
   "Thanks, your feedback is anonymous to your trainer."
2. Second answer -> **409** `DUPLICATE_FEEDBACK` (`UNIQUE(request_id, learner_id)`); closed request -> **409**
   `FEEDBACK_REQUEST_CLOSED`; not enrolled -> **403** `NOT_ENROLLED_IN_COURSE`; bad ratings -> **400**.

### FR-M5-26 Admin trainer insights (read-only)
**Role:** ADMIN - **Story:** As an admin, I want an overview of how trainers are rated, so that I can support them.

Acceptance criteria:
1. `GET /api/v1/trainer-feedback/admin/insights?courseId&from&to&flaggedOnly` returns one row per trainer: courses,
   requests, answers, category averages, last request date, trend (UP / DOWN / SAME / NONE vs the previous answered
   request) and `needsAttention`.
2. `from` after `to` -> **400** `INVALID_DATE_RANGE`.
3. `GET /api/v1/trainer-feedback/admin/trainers/{trainerId}` returns every request with every answer **and the
   learner's name and e-mail** (for abuse cases); unknown trainer -> **404** `TRAINER_NOT_FOUND`.
4. There is no endpoint to edit or delete feedback (checked by a test on the OpenAPI document).

### FR-M5-27 "Needs attention" flag
**Role:** ADMIN - Acceptance criteria:
1. `needsAttention = true` when the trainer's overall average is **below 3.0 with at least 3 answers**.
2. Flagged trainers are listed first and get a red "Needs attention" badge; `flaggedOnly=true` keeps only them.

---

## 3. Non-functional requirements

| ID | Area | Requirement | How it is met |
|---|---|---|---|
| NFR-M5-01 | Security: authentication | Every non-public M5 endpoint needs M1's JWT; missing, invalid, expired or tampered token -> **401** `UNAUTHENTICATED` | `ReviewSecurityConfig`: own `SecurityFilterChain` (order 20, `securityMatcher` on M5 URLs only) using M1's `JwtDecoder` and `LmsJwtAuthenticationConverter` |
| NFR-M5-02 | Security: authorisation | Valid token but wrong role -> **403** `ACCESS_DENIED`; valid role but not the owner -> **403** with a specific code (`NOT_ENROLMENT_OWNER`, `ENROLMENT_NOT_COMPLETED`, `NOT_REVIEW_OWNER`, `NOT_COURSE_TRAINER`, `NOT_REQUEST_OWNER`, `NOT_ENROLLED_IN_COURSE`) | URL role rules in the chain + the same checks again in every service |
| NFR-M5-03 | Security: role source | The role is taken from the token subject and re-read from the database on every request; the frontend role only decides which screen is shown | M1's converter; tests use real signed JWTs |
| NFR-M5-04 | Privacy | Public reviews expose no learner/enrolment IDs ("First L." only). Trainer-feedback answers are anonymous to the trainer (no identity fields, 3-answer threshold, comments unsorted by time). Only ADMIN sees who wrote an answer. Nothing of Trainer Feedback is public | DTO design; `TrainerFeedbackPrivacyTest` (reflection) |
| NFR-M5-05 | Validation | Bean Validation on every body (`@Valid`), repeated in services, enforced again by database constraints (rating 1-5, comment <= 1000, reason <= 500, REJECTED needs a reason, one review per enrolment, one open request per course, one answer per learner) | DTOs, `ReviewRules`, V8_1 / V8_2 constraints |
| NFR-M5-06 | Error format | Every M5 error has one JSON shape: `timestamp, status, error, code, message, path, validationErrors, traceId`; `traceId` is also sent as `X-Trace-Id`; unexpected errors return 500 without internal details | `ReviewExceptionHandler` (scoped to `com.revature.lms.review`), `ReviewSecurityErrorWriter` |
| NFR-M5-07 | Data integrity | Writes are `@Transactional`; deletes are soft; events are handled after commit | services, `is_active` |
| NFR-M5-08 | API documentation | Every endpoint in Swagger with `bearerAuth` and 400/401/403/404/409 documented | `ReviewOpenApiTest`, `TrainerFeedbackOpenApiTest` |
| NFR-M5-09 | Test coverage | Backend M5 >= 80% lines, services >= 85%; frontend review files >= 70%. Last measured (2026-12-06): M5 backend lines 99.4%, services 100%; frontend review files 98.4% statements | JaCoCo (`backend/target/site/jacoco`), `npm run test:coverage` |
| NFR-M5-10 | Testing levels | Unit (Mockito), repository (H2 + PostgreSQL), MockMvc API/security, `@SpringBootTest` flows, Jest, Cypress E2E, Postman | see section 4 |
| NFR-M5-11 | Merge safety | M5 code only in `com.revature.lms.review`, migrations `V8`, `V8_1`, `V8_2`, frontend `src/app/reviews`, `src/components/reviews`, review-prefixed services/tests. Other modules' tables (course, enrollment, user) are read through gateway interfaces with JDBC adapters, never through new entities. No global beans (JwtDecoder, CORS, OpenAPI, PasswordEncoder) | package layout, `CourseGateway`, `EnrollmentGateway`, `FeedbackEnrollmentGateway`, `ReviewerDirectory`, `FeedbackPeopleDirectory` |
| NFR-M5-12 | Performance | List pages are paginated (max 50); indexes on `(course_id, status, is_active)`, `(user_id, is_active)`, trainer/learner lookups; course and trainer names fetched in one query per page | V8_1 / V8_2 indexes, `findNames` |
| NFR-M5-13 | Usability | Loading, empty and error states on every page; friendly messages for 403/404/409; mock mode with a "Demo data" banner when `NEXT_PUBLIC_USE_MOCKS=true` | `ReviewStates`, `ReviewSession` |

---

## 4. Traceability

Backend test classes are in `backend/src/test/java/com/revature/lms/review/` (Trainer Feedback under
`trainerfeedback/`). Jest suites are in `frontend/src/tests/reviews/`, Cypress specs in `frontend/cypress/e2e/reviews/`,
the Postman collection in `DOCS/postman/`.

| FR | Endpoint(s) | Frontend page | Proving tests |
|---|---|---|---|
| FR-M5-01 | `GET /api/v1/reviews/eligible` | `/reviews` (learner home) | `ReviewServiceTest.LearnerLists` (`eligibleList...`), `ReviewGatewaysTest`, `ReviewApiTest.LearnerEndpoints#myReviewsAndReviewableEnrolments`; Jest `ReviewPages` "learner home"; Cypress `review-demo-flow` 1; Postman "2 Reviews - Learner / Courses I can review" |
| FR-M5-02 | `POST /api/v1/enrolments/{enrolmentId}/reviews` | `/reviews/new?enrolmentId=` | `ReviewServiceTest.CreateReview`, `ReviewApiTest.LearnerEndpoints#learnerCreatesAReview201`, `#invalidBodyIs400WithFieldErrors`, `ReviewRepositoryTest`, `ReviewSchemaPostgresTest#ratingMustBeBetweenOneAndFive`; `ReviewFlowH2IntegrationTest`; Jest `ReviewPages` "write a review deep link", `ReviewComponents`; Cypress `review-demo-flow` 1-2, `review-mock-flow`; Postman folder 2 |
| FR-M5-03 | same as FR-M5-02 | `/reviews/new` | `ReviewServiceTest.CreateReview#secondReviewForTheSameEnrolmentIs409`, `#raceOnTheUniqueConstraintIsAlso409`, `#aDeletedReviewIsReusedSoTheLearnerCanReviewAgain`, `ReviewRepositoryTest#onlyOneReviewRowPerEnrolment`, `ReviewSchemaPostgresTest#oneReviewPerEnrolment`; Cypress `review-demo-flow` 2; Postman "Write the same review again -> 409" |
| FR-M5-04 | `PUT /api/v1/reviews/{reviewId}` | `/reviews` (Edit on "Already reviewed") | `ReviewServiceTest.UpdateReview`, `ReviewApiTest.LearnerEndpoints#learnerEditsAndDeletesOwnReview`, `#editingSomeoneElsesReviewIs403`; Jest `ReviewPages` "learner home"; Postman "Edit my review" |
| FR-M5-05 | `DELETE /api/v1/reviews/{reviewId}` | `/reviews` (Delete) | `ReviewServiceTest.DeleteReview`, `ReviewApiTest.LearnerEndpoints#adminMayDeleteButTrainerMayNot`, `ReviewRepositoryTest#findByIdAndActiveTrueHidesSoftDeletedReviews`; Postman "Delete my React review", "Delete it again -> 404" |
| FR-M5-06 | `GET /api/v1/reviews/me` | `/reviews` | `ReviewServiceTest.LearnerLists#myReviewsShowEveryStatusWithCourseNameAndReason`, `ReviewRepositoryTest#myReviewsAreActiveOnesOfThatLearnerNewestFirst`; Jest `ReviewPages` "a rejected review shows the admin's reason"; Cypress `review-demo-flow` 6; Postman "My reviews" |
| FR-M5-07 | `GET /api/v1/courses/{courseId}/reviews`, `GET /api/v1/courses/{courseId}/rating-summary` | `/reviews/course/[courseId]` | `ReviewServiceTest.CourseReviews`, `ReviewServiceTest.Summary`, `ReviewApiTest.PublicEndpoints`, `ReviewRepositoryTest#courseListContainsOnlyApprovedActiveReviews...`, `#ratingCountsGroupApprovedActiveReviewsByCourseAndStars`; Jest `ReviewPages` "course reviews page"; Cypress `review-demo-flow` 5; Postman folders 1 and 4 |
| FR-M5-08 | `GET /api/v1/reviews/moderation`, `GET /api/v1/reviews/moderation/stats` | `/reviews/moderation` | `ReviewModerationServiceTest#queueDefaultsToPendingOldestFirst`, `#queueCanFilterByAnyStatusOrShowAll`, `#unknownStatusFilterIs400`, `#statsCountEveryStatusIncludingZero`, `ReviewApiTest.ModerationEndpoints`, `ReviewRepositoryTest#moderationQueueCanBeFilteredByStatusOrShowAllActive`; Jest `ReviewPages` "admin moderation page"; Cypress `review-demo-flow` 3-4; Postman folder 3 |
| FR-M5-09 | `PATCH /api/v1/reviews/{reviewId}/approve` | `/reviews/moderation` | `ReviewModerationServiceTest#approveRecordsWhoAndWhenAndPublishesEvent`, `#approvingTwiceIs409`, `ReviewApiTest.ModerationEndpoints#approveAndReject`; `ReviewFlowH2IntegrationTest` / `ReviewFlowPostgresIntegrationTest` (`learnerReviewsAdminModeratesAndTheCoursePageUpdates`); Cypress `review-demo-flow` 4-5; Postman "Approve the learner's review" |
| FR-M5-10 | `PATCH /api/v1/reviews/{reviewId}/reject` | `/reviews/moderation` (reason form) | `ReviewModerationServiceTest#rejectStoresTheTrimmedReasonAndPublishesEvent`, `#rejectNeedsAReasonOfFiveToFiveHundredCharacters`, `ReviewApiTest.ModerationEndpoints#rejectWithoutReasonIs400AndRepeatedDecisionIs409`, `ReviewSchemaPostgresTest#rejectedReviewNeedsAReasonAndStatusIsChecked`; Jest `ReviewComponents`; Postman "Reject the spam review" |
| FR-M5-11 | `GET /api/v1/reviews/trainer/courses`, `GET /api/v1/reviews/trainer/courses/{courseId}` | `/reviews/trainer`, `/reviews/trainer/[courseId]` | `TrainerFeedbackServiceTest`, `ReviewApiTest.TrainerEndpoints`, `ReviewGatewaysTest#listsATrainersActiveCoursesByName`; Jest `ReviewPages` "trainer feedback"; Cypress `review-demo-flow` 7; Postman folder 5 |
| FR-M5-12 | events (no endpoint) | - | `ReviewServiceTest.CreateReview#publishesReviewSubmittedEvent`, `ReviewModerationServiceTest` (`...PublishesEvent`), `ReviewNotificationBridgeTest` |
| FR-M5-20 | `GET /api/v1/trainer-feedback/trainer/courses`, `POST /api/v1/trainer-feedback/trainer/requests` | `/reviews/teaching` | `FeedbackRequestServiceTest#trainerRequestsFeedbackOnOwnCourseAndLearnersAreAnnounced`, `#onlyOneOpenRequestPerCourse`, `#closeDateMustBeInTheFuture`, `#anotherTrainersCourseIsForbiddenAndAMissingCourseIsNotFound`, `TrainerFeedbackApiTest.TrainerSide#requestFeedbackReturns201`, `#requestBodyIsValidated`, `TrainerFeedbackSchemaPostgresTest#onlyOneOpenRequestPerCourseButClosedOnesMayPileUp`, `TrainerFeedbackNotificationBridgeTest`; Jest `ReviewTrainerFeedbackPages` "trainer: My teaching feedback"; Cypress `review-trainer-feedback` 1; Postman folder 6 |
| FR-M5-21 | `POST /api/v1/trainer-feedback/trainer/requests/{requestId}/close` | `/reviews/teaching` (Close request) | `FeedbackRequestServiceTest#trainerClosesOwnOpenRequestEarly`, `#closingAClosedOrExpiredRequestIsAConflict`, `#closingAnotherTrainersRequestIsForbidden`, `TrainerFeedbackRequestTest`; Postman "Close the Spring request early", "Close it again -> 409" |
| FR-M5-22 | `GET /api/v1/trainer-feedback/trainer/requests`, `GET .../requests/{requestId}/results` | `/reviews/teaching` | `FeedbackRequestServiceTest#fromThreeAnswersTheTrainerSeesAveragesAndAnonymousCommentsInNoParticularOrder`, `#anotherTrainersRequestIsForbiddenAndAMissingOneIsNotFound`, `TrainerFeedbackPrivacyTest`, `TrainerFeedbackApiTest.TrainerSide#resultsAndListAreAnonymous`, `FeedbackAveragesTest`; Cypress `review-trainer-feedback` 3; Postman "My requests with results" |
| FR-M5-23 | same as FR-M5-22 | `/reviews/teaching` ("Waiting for more responses") | `FeedbackRequestServiceTest#belowThreeAnswersNothingButTheCountIsShown`; Jest `ReviewTrainerFeedbackPages` "shows the 3-response threshold..."; `TrainerFeedbackFlowH2IntegrationTest`; Postman "Trainer: still hidden with 1 answer" |
| FR-M5-24 | `GET /api/v1/trainer-feedback/learner/requests` | `/reviews` ("Feedback requests" cards) | `FeedbackAnswerServiceTest#learnerSeesOpenRequestsOfTheirCoursesAndWhichOnesTheyAnswered`, `TrainerFeedbackGatewaysTest`, `TrainerFeedbackApiTest.LearnerSide#listOpenRequests`, `#learnersCannotReadResultsOrInsights`; Jest `ReviewTrainerFeedbackPages` "learner: feedback requests"; Postman folder 7 |
| FR-M5-25 | `POST /api/v1/trainer-feedback/learner/requests/{requestId}/responses` | `/reviews/feedback/[requestId]` | `FeedbackAnswerServiceTest#enrolledLearnerAnswersOnceAndIsThanked`, `#answeringTwiceIsAConflictEvenInARace`, `#closedOrExpiredRequestIsAConflict`, `#notEnrolledIsForbidden`, `#ratingsMustBeOneToFiveAndOverallIsRequired`, `TrainerFeedbackRepositoryTest#aLearnerAnswersARequestOnlyOnce`, `TrainerFeedbackSchemaPostgresTest#aLearnerAnswersOnceWithRatingsFromOneToFive`, `TrainerFeedbackApiTest.LearnerSide`; Cypress `review-trainer-feedback` 2; Postman folder 7 |
| FR-M5-26 | `GET /api/v1/trainer-feedback/admin/insights`, `GET /api/v1/trainer-feedback/admin/trainers/{trainerId}` | `/reviews/insights`, `/reviews/insights/[trainerId]` | `TrainerInsightsServiceTest` (`aCourseFilter...`, `aDateRange...`, `trendGoesDownOrStaysTheSame`, `detailShowsEveryRequestAndWhoWroteEachAnswer`, `fromAfterToIsABadRequest`, `onlyAdminsSeeInsights`), `TrainerFeedbackApiTest.AdminSide`, `TrainerFeedbackOpenApiTest#nothingCanEditOrDeleteFeedback`, `TrainerFeedbackFlowH2IntegrationTest` (`trainerAsksLearnersAnswerAnonymouslyAndAdminSeesInsights`); Jest `ReviewTrainerFeedbackPages` "admin: Trainer insights"; Cypress `review-trainer-feedback` 4; Postman folder 8 |
| FR-M5-27 | `GET /api/v1/trainer-feedback/admin/insights?flaggedOnly=true` | `/reviews/insights` (red badge) | `TrainerInsightsServiceTest#everyTrainerGetsARowFlaggedOnesFirst`, `#flaggedOnlyKeepsTheTrainersThatNeedAttention`; Jest `ReviewFeedbackBadges`, `ReviewTrainerFeedbackPages` "table of trainers with the Needs attention badge..."; Postman "Trainer insights", "Insights, flagged only" |

| NFR | Proving tests |
|---|---|
| NFR-M5-01/02/03 | `ReviewApiTest.Authentication` (`noTokenIs401WithMyErrorJson`, `tamperedOrGarbageTokenIs401`, `tokenOfADeletedUserIs401`, `wrongRoleIs403NotA401`), `TrainerFeedbackApiTest.Security`; Postman 401/403 requests |
| NFR-M5-04 | `TrainerFeedbackPrivacyTest`, `TrainerFeedbackApiTest.TrainerSide#resultsAndListAreAnonymous`, `IdentityReviewerDirectoryTest#showsFirstNameAndLastInitial`; Postman "no learner identity anywhere" |
| NFR-M5-05 | `ReviewSchemaPostgresTest`, `TrainerFeedbackSchemaPostgresTest`, service validation tests |
| NFR-M5-06 | `ReviewApiTest` (`callerTraceIdIsEchoedAndUnsafeOnesAreReplaced`, `brokenJsonIs400`, `wrongContentTypeIs415`, `unexpectedErrorIs500WithoutLeakingDetails`, `otherModulesKeepTheirOwnSecurityAndErrorFormat`); every Postman error request checks the eight error fields |
| NFR-M5-08 | `ReviewOpenApiTest`, `TrainerFeedbackOpenApiTest` |
| NFR-M5-11 | `ReviewApiTest.Authentication#otherModulesKeepTheirOwnSecurityAndErrorFormat`, `ReviewGatewaysTest`, `TrainerFeedbackGatewaysTest` |

The Cypress step numbers refer to the order of the `it(...)` blocks in each spec.

---

## 5. Known limitations

- **Course and enrolment data are read with SQL** through M5's gateway interfaces (`JdbcReviewCourseGateway`,
  `JdbcReviewEnrollmentGateway`, `JdbcFeedbackEnrollmentGateway`). When M2/M4 publish services, only new adapters are
  needed; the interfaces stay the same.
- **Trainer insights are computed in Java** after loading the matching requests and answers. This fits the expected
  volume (a few requests per course); a large installation would need SQL aggregation.
- **No automatic closing job**: a request past its `closes_at` is treated as closed when read; its stored status
  changes to CLOSED the next time it is touched (e.g. a new request on the same course).
- **Migration numbering**: the M5 migrations were renumbered from `V5`, `V5_1`, `V5_2` to `V8`, `V8_1`, `V8_2` when
  merged into develop. Build with `clean` so old copies in `target/classes` are not run, and recreate a local database
  that still lists versions 5 / 5.1 / 5.2 in `flyway_schema_history` (see M5-INTEGRATION-NOTES section 7).
- **The Postman collection changes data** (writes reviews, answers a request). Run it once against a freshly started
  H2 demo backend; restart the backend to run it again.
- Reviews have no admin "edit" (admins approve, reject or delete only), and trainers cannot reply to reviews.
