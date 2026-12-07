# M5 - Reviews & Learner Feedback: Diagrams

All diagrams are Mermaid and render on GitHub. Requirement IDs (FR-M5-xx) refer to
[M5-REQUIREMENTS.md](M5-REQUIREMENTS.md).

Contents:
1. Use cases per role
2. ER diagram
3. State diagrams
4. Sequence diagrams
5. Activity diagrams
6. Component / package diagram
7. Class diagram (domain and services)

---

## 1. Use cases per role

```mermaid
flowchart LR
    learner(["Learner"])
    trainer(["Trainer"])
    admin(["Admin"])
    visitor(["Visitor - no login"])

    subgraph REV["Course Reviews"]
        UC01["See courses I can review - FR-M5-01"]
        UC02["Write a review - FR-M5-02/03"]
        UC04["Edit my review - FR-M5-04"]
        UC05["Delete a review - FR-M5-05"]
        UC06["See my reviews and status - FR-M5-06"]
        UC07["Read approved reviews and rating summary - FR-M5-07"]
        UC08["Moderation queue and stats - FR-M5-08"]
        UC09["Approve a review - FR-M5-09"]
        UC10["Reject with a reason - FR-M5-10"]
        UC11["Feedback on my courses - FR-M5-11"]
    end

    subgraph TF["Trainer Feedback - private"]
        UC20["Request feedback on my course - FR-M5-20"]
        UC21["Close my request - FR-M5-21"]
        UC22["Read anonymous results, 3+ answers - FR-M5-22/23"]
        UC24["See open feedback requests - FR-M5-24"]
        UC25["Answer a request once - FR-M5-25"]
        UC26["Trainer insights, read-only - FR-M5-26"]
        UC27["See Needs attention flag - FR-M5-27"]
    end

    learner --> UC01 & UC02 & UC04 & UC05 & UC06 & UC07 & UC24 & UC25
    visitor --> UC07
    trainer --> UC07 & UC11 & UC20 & UC21 & UC22
    admin --> UC05 & UC07 & UC08 & UC09 & UC10 & UC11 & UC26 & UC27
```

| Role | Course Reviews | Trainer Feedback |
|---|---|---|
| Learner | see courses I can review, write (completed + own enrolment, once), edit (back to PENDING), delete, see my reviews with status and rejection reason, read public reviews | see open requests of my courses, answer each once (anonymous to the trainer); never reads results |
| Trainer | read rating summary + approved reviews of **own** courses only, read public reviews | request feedback on an own course (one open at a time), close it, read anonymous results from 3 answers on |
| Admin | moderation queue + stats, approve, reject with reason, delete any review, see feedback of every course | trainer insights (averages, trend, Needs attention), trainer detail with learner names; read-only |
| Visitor | read approved reviews and rating summary | nothing (private) |

---

## 2. ER diagram

M5 owns `review` (created in V1 by the team, extended by `V5` and `V5_1`), `trainer_feedback_request` and
`trainer_feedback_response` (`V5_2`). `user` (M1), `course` (M2) and `enrollment` (M4) belong to other modules: M5
references them with foreign keys and reads them, never writes them.

```mermaid
erDiagram
    USER ||--o{ ENROLLMENT : "enrols (M4)"
    COURSE ||--o{ ENROLLMENT : "has (M4)"
    USER ||--o{ COURSE : "trains (trainer_id)"

    ENROLLMENT ||--o| REVIEW : "reviewed once (uq_enrollment_id)"
    COURSE ||--o{ REVIEW : "course_id (copy)"
    USER ||--o{ REVIEW : "user_id = author"
    USER |o--o{ REVIEW : "moderated_by = admin"

    COURSE ||--o{ TRAINER_FEEDBACK_REQUEST : "course_id"
    USER ||--o{ TRAINER_FEEDBACK_REQUEST : "trainer_id"
    TRAINER_FEEDBACK_REQUEST ||--o{ TRAINER_FEEDBACK_RESPONSE : "answers"
    USER ||--o{ TRAINER_FEEDBACK_RESPONSE : "learner_id"

    USER {
        bigint user_id PK
        varchar email
        varchar first_name
        varchar last_name
        boolean is_active
    }
    COURSE {
        bigint course_id PK
        bigint trainer_id FK
        varchar name
        varchar status
        boolean is_active
    }
    ENROLLMENT {
        bigint enrollment_id PK
        bigint user_id FK
        bigint course_id FK
        varchar status "ACTIVE, COMPLETED, CANCELLED"
        timestamptz completed_at
    }
    REVIEW {
        bigint review_id PK "identity (V5_1)"
        bigint enrollment_id FK,UK "NOT NULL, one review per enrolment"
        bigint course_id FK "copied from enrolment"
        bigint user_id FK "copied from enrolment"
        bigint rating "1-5 (ck_review_rating)"
        varchar comment "max 1000"
        varchar status "PENDING, APPROVED, REJECTED"
        boolean is_active "soft delete"
        bigint moderated_by FK
        timestamptz moderated_at
        varchar rejection_reason "max 500, required when REJECTED"
        timestamptz created_at
        timestamptz updated_at
    }
    TRAINER_FEEDBACK_REQUEST {
        bigint request_id PK
        bigint course_id FK
        bigint trainer_id FK
        varchar status "OPEN, CLOSED - one OPEN per course"
        varchar message "max 500"
        timestamptz opens_at
        timestamptz closes_at "after opens_at"
        timestamptz closed_at
        timestamptz created_at
        timestamptz updated_at
    }
    TRAINER_FEEDBACK_RESPONSE {
        bigint response_id PK
        bigint request_id FK
        bigint learner_id FK
        integer overall_rating "1-5, required"
        integer clarity_rating "1-5, optional"
        integer pace_rating "1-5, optional"
        integer helpfulness_rating "1-5, optional"
        integer engagement_rating "1-5, optional"
        varchar comment "max 1000"
        timestamptz created_at
    }
```

Constraints and indexes added by M5:

| Table | Constraint / index | Purpose |
|---|---|---|
| review | `uq_enrollment_id` (V1), `fk_enrollment_id` (V1) | one review per enrolment |
| review | `review_status_check`, `idx_review_status_active` (V5) | valid status, moderation queue |
| review | `ck_review_rating`, `ck_review_comment_length`, `ck_review_rejection_reason`, `fk_review_course`, `fk_review_user` (V5_1) | data rules in the database |
| review | `idx_review_course_status (course_id, status, is_active)`, `idx_review_user (user_id, is_active)` (V5_1) | course page, rating summary, "my reviews" |
| trainer_feedback_request | `uq_tf_request_one_open_per_course` (partial unique index `WHERE status = 'OPEN'`) | one open request per course |
| trainer_feedback_request | `ck_tf_request_status`, `ck_tf_request_closes_after_opens`, `idx_tf_request_trainer` | valid status/dates, trainer and admin lists |
| trainer_feedback_response | `uq_tf_response_request_learner`, `ck_tf_response_ratings`, `idx_tf_response_learner` | answer once, ratings 1-5, "answered?" lookup |

---

## 3. State diagrams

### 3.1 Review status

```mermaid
stateDiagram-v2
    [*] --> PENDING : learner writes review (POST, 201)
    PENDING --> APPROVED : admin approves (PATCH approve)
    PENDING --> REJECTED : admin rejects with reason (PATCH reject)
    APPROVED --> REJECTED : admin takes it down with reason
    REJECTED --> APPROVED : admin approves after all (reason cleared)
    APPROVED --> PENDING : learner edits (PUT)
    REJECTED --> PENDING : learner edits (PUT, reason cleared)
    PENDING --> PENDING : learner edits (PUT)

    PENDING --> Deleted : owner or admin deletes
    APPROVED --> Deleted : owner or admin deletes
    REJECTED --> Deleted : owner or admin deletes
    Deleted --> PENDING : learner reviews the enrolment again (row reused)

    note right of APPROVED
        Only APPROVED and active reviews are public
        and counted in the rating summary.
        Approve twice or reject twice = 409.
    end note
    note right of Deleted
        Soft delete: is_active = false.
        Hidden everywhere, row kept.
    end note
```

### 3.2 Trainer feedback request status

```mermaid
stateDiagram-v2
    [*] --> OPEN : trainer requests feedback (POST, 201)
    OPEN --> OPEN : learner answers (once per learner)
    OPEN --> CLOSED : trainer closes early (POST close)
    OPEN --> CLOSED : closes_at has passed
    CLOSED --> [*]

    note right of OPEN
        One OPEN request per course (409 otherwise).
        Learners see it under Feedback requests.
    end note
    note right of CLOSED
        No more answers (409 FEEDBACK_REQUEST_CLOSED).
        Results stay visible to the trainer (3+ answers)
        and to admins.
    end note
```

---

## 4. Sequence diagrams

### 4.1 Learner submits a review -> admin approves -> course page

```mermaid
sequenceDiagram
    autonumber
    actor L as Learner
    actor A as Admin
    actor V as Visitor
    participant UI as Next.js pages (/reviews)
    participant SEC as reviewSecurityFilterChain
    participant RC as ReviewController
    participant RS as ReviewService
    participant EG as EnrollmentGateway (JDBC)
    participant RR as ReviewRepository
    participant MC as ReviewModerationController
    participant MS as ReviewModerationService
    participant CC as CourseReviewController
    participant DB as PostgreSQL (monolith)
    participant M6 as M6 NotificationService

    L->>UI: pick stars + comment, Submit
    UI->>SEC: POST /api/v1/enrolments/9201/reviews (Bearer JWT)
    SEC->>SEC: verify JWT (M1 decoder), role LEARNER?
    SEC->>RC: authenticated LmsUserPrincipal
    RC->>RS: createReview(actor, 9201, request)
    RS->>EG: findById(9201)
    EG->>DB: SELECT ... FROM enrollment
    DB-->>EG: user 9004, course 9101, COMPLETED
    RS->>RS: owner? completed? rating/comment valid?
    RS->>RR: findByEnrollmentId(9201)
    RR-->>RS: none
    RS->>RR: saveAndFlush(review PENDING)
    RR->>DB: INSERT INTO review
    RS-->>RS: publish ReviewSubmittedEvent
    RS-->>RC: ReviewResponse
    RC-->>UI: 201 Created (PENDING)
    UI-->>L: "Your review is pending approval"

    A->>UI: open /reviews/moderation
    UI->>SEC: GET /api/v1/reviews/moderation?status=PENDING
    SEC->>MC: role ADMIN
    MC->>MS: getQueue(actor, PENDING, 0, 20)
    MS->>RR: findByStatusAndActiveTrue(...)
    RR->>DB: SELECT ... ORDER BY created_at
    MC-->>UI: 200 page of reviews
    A->>UI: Approve
    UI->>SEC: PATCH /api/v1/reviews/{id}/approve
    SEC->>MC: role ADMIN
    MC->>MS: approve(actor, id)
    MS->>RR: saveAndFlush(status APPROVED, moderated_by, moderated_at)
    RR->>DB: UPDATE review
    MS-->>M6: ReviewModeratedEvent -> bridge -> NotificationEvent
    Note over M6: saved after commit (TransactionalEventListener)
    MC-->>UI: 200 APPROVED

    V->>UI: open /reviews/course/9101
    UI->>SEC: GET /api/v1/courses/9101/rating-summary (no token)
    SEC->>CC: permitAll
    CC->>RS: getRatingSummary(9101)
    RS->>RR: count APPROVED active reviews per star
    RR->>DB: SELECT rating, count(*) GROUP BY rating
    CC-->>UI: 200 average 4.5, 2 reviews, stars
    UI->>SEC: GET /api/v1/courses/9101/reviews?sort=newest
    CC-->>UI: 200 approved reviews ("Leo L.")
    UI-->>V: average, star bars, review list
```

### 4.2 Trainer requests feedback -> learners answer -> anonymous results -> admin insights

```mermaid
sequenceDiagram
    autonumber
    actor T as Trainer
    actor L as Learner
    actor A as Admin
    participant UI as Next.js pages
    participant SEC as reviewSecurityFilterChain
    participant TC as TrainerFeedbackRequestController
    participant FRS as FeedbackRequestService
    participant LC as LearnerFeedbackController
    participant FAS as FeedbackAnswerService
    participant IC as TrainerInsightsController
    participant TIS as TrainerInsightsService
    participant CG as CourseGateway / FeedbackEnrollmentGateway
    participant REPO as Request + Submission repositories
    participant M6 as M6 NotificationService

    T->>UI: /reviews/teaching, Request feedback (Spring Boot APIs)
    UI->>SEC: POST /api/v1/trainer-feedback/trainer/requests
    SEC->>TC: role TRAINER
    TC->>FRS: create(actor, courseId 9102, message, closesAt)
    FRS->>CG: findById(9102) - trainer is owner?
    FRS->>REPO: any OPEN request for 9102? (else 409)
    FRS->>REPO: saveAndFlush(request OPEN)
    FRS->>CG: enrolledLearnerIds(9102)
    FRS-->>M6: FeedbackRequestedEvent(learnerIds) -> one notification each
    TC-->>UI: 201 OPEN, responseCount 0

    L->>UI: /reviews - Feedback requests card, Give feedback
    UI->>SEC: GET /api/v1/trainer-feedback/learner/requests
    SEC->>LC: role LEARNER
    LC->>FAS: getMyOpenRequests(actor)
    LC-->>UI: 200 open requests (answered = false)
    L->>UI: overall + categories + comment, Send
    UI->>SEC: POST /api/v1/trainer-feedback/learner/requests/{id}/responses
    LC->>FAS: submit(actor, id, body)
    FAS->>CG: isEnrolled(learner, course)? (else 403)
    FAS->>REPO: request open? already answered? (else 409)
    FAS->>REPO: save response
    LC-->>UI: 201 "Thanks, your feedback is anonymous to your trainer."

    T->>UI: /reviews/teaching - Results
    UI->>SEC: GET /api/v1/trainer-feedback/trainer/requests/{id}/results
    TC->>FRS: getResults(actor, id) - own request? (else 403)
    FRS->>REPO: answers of the request
    alt fewer than 3 answers
        FRS-->>UI: 200 responseCount only, averages null, comments []
    else 3 or more answers
        FRS-->>UI: 200 averages + comments, no learner id/name/e-mail
    end

    A->>UI: /reviews/insights
    UI->>SEC: GET /api/v1/trainer-feedback/admin/insights?flaggedOnly=false
    SEC->>IC: role ADMIN
    IC->>TIS: getInsights(actor, courseId, from, to, flaggedOnly)
    TIS->>REPO: requests + answers (filtered)
    TIS->>TIS: averages, trend, needsAttention = overall < 3.0 with 3+ answers
    IC-->>UI: 200 trainers, flagged first
    A->>UI: click a trainer
    UI->>SEC: GET /api/v1/trainer-feedback/admin/trainers/{trainerId}
    IC->>TIS: getTrainerDetail(...)
    IC-->>UI: 200 every request, every answer with learner name and e-mail
```

---

## 5. Activity diagrams

### 5.1 Write a review

```mermaid
flowchart TD
    S([Learner opens /reviews]) --> E["GET /reviews/eligible"]
    E --> C{"Enrolment COMPLETED and not reviewed?"}
    C -- "no: ACTIVE" --> G["Card greyed out: finish the course first"] --> X([End])
    C -- "no: already reviewed" --> R["Card under Already reviewed: Edit / Delete"] --> X
    C -- yes --> F["Write a review form: stars + comment"]
    F --> V{"Rating chosen and comment 10-1000 chars?"}
    V -- no --> F
    V -- yes --> P["POST /enrolments/{id}/reviews"]
    P --> A{"Response"}
    A -- 201 --> OK["Pending approval message, card moves to Already reviewed"] --> X
    A -- 400 --> F
    A -- "403 / 404 / 409" --> M["Friendly message (not yours, not completed, not found, already reviewed)"] --> X
```

### 5.2 Moderate a review

```mermaid
flowchart TD
    S([Admin opens /reviews/moderation]) --> Q["GET moderation/stats + moderation?status=PENDING"]
    Q --> E{"Queue empty?"}
    E -- yes --> N["Empty state: nothing to moderate"] --> X([End])
    E -- no --> D{"Decision for a review"}
    D -- Approve --> AP["PATCH /reviews/{id}/approve"]
    D -- Reject --> RF["Reason form 5-500 chars"] --> RJ["PATCH /reviews/{id}/reject"]
    AP --> RES{"Response"}
    RJ --> RES
    RES -- 200 --> U["Card removed, stat cards refreshed"]
    U --> EV["ReviewModeratedEvent: M6 notifies the learner after commit"]
    EV --> PUB{"Approved?"}
    PUB -- yes --> CP["Visible on /reviews/course/{courseId}, summary updated"] --> Q
    PUB -- no --> MR["Learner sees the reason on My reviews"] --> Q
    RES -- "409 already decided / 404" --> ERR["Error shown on the card"] --> Q
```

---

## 6. Component / package diagram

```mermaid
flowchart TB
    subgraph FE["Frontend - Next.js (frontend/src)"]
        direction TB
        subgraph PAGES["app/reviews"]
            P1["/reviews - learner home"]
            P2["/reviews/new"]
            P3["/reviews/course/[courseId]"]
            P4["/reviews/moderation"]
            P5["/reviews/trainer, /reviews/trainer/[courseId]"]
            P6["/reviews/teaching"]
            P7["/reviews/feedback/[requestId]"]
            P8["/reviews/insights, /reviews/insights/[trainerId]"]
        end
        COMP["components/reviews: atoms, molecules, organisms, ReviewShell, ReviewRoleGate, ReviewSession (mock View-as)"]
        SVC["services: review-service.ts, review-trainer-feedback-service.ts (+ mocks)"]
        API["services/api.ts - axios + Bearer token (shared)"]
        PAGES --> COMP --> SVC --> API
    end

    subgraph BE["Backend - com.revature.lms.review"]
        direction TB
        SEC["security: ReviewSecurityConfig - reviewSecurityFilterChain @Order 20, ReviewSecurityErrorWriter"]
        subgraph PRES["presentation"]
            C1["ReviewController"]
            C2["CourseReviewController"]
            C3["ReviewModerationController"]
            C4["TrainerFeedbackController"]
            C5["trainerfeedback: TrainerFeedbackRequestController, LearnerFeedbackController, TrainerInsightsController"]
            EH["ReviewExceptionHandler - one error JSON"]
        end
        subgraph APP["application/service"]
            S1["ReviewService"]
            S2["ReviewModerationService"]
            S3["TrainerFeedbackService"]
            S4["trainerfeedback: FeedbackRequestService, FeedbackAnswerService, TrainerInsightsService"]
            GW["Gateway interfaces: EnrollmentGateway, CourseGateway, ReviewerDirectory, FeedbackEnrollmentGateway, FeedbackPeopleDirectory"]
        end
        subgraph REPO["repository"]
            R1["ReviewRepository (JPA)"]
            R2["TrainerFeedbackRequestRepository, TrainerFeedbackSubmissionRepository (JPA)"]
            J1["JdbcReviewEnrollmentGateway, JdbcReviewCourseGateway, JdbcFeedbackEnrollmentGateway"]
            J2["IdentityReviewerDirectory, IdentityFeedbackPeopleDirectory (M1 UserRepository)"]
        end
        EVT["event: ReviewSubmittedEvent, ReviewModeratedEvent, FeedbackRequestedEvent + notification bridges"]
        SEC --> PRES
        PRES --> APP
        APP --> R1 & R2
        GW -. implemented by .-> J1 & J2
        APP --> EVT
    end

    subgraph OTHER["Other modules (used, never edited)"]
        M1["M1 identity: JwtDecoder, LmsJwtAuthenticationConverter, LmsUserPrincipal, UserRepository"]
        M6["M6 NotificationService (NotificationEvent listener)"]
        DBT["Tables: user (M1), course (M2), enrollment (M4)"]
    end

    DB[("PostgreSQL schema monolith: review, trainer_feedback_request, trainer_feedback_response")]

    API -- "HTTPS JSON /api/v1/..." --> SEC
    SEC -. uses .-> M1
    J2 -. uses .-> M1
    J1 -- "read-only SQL" --> DBT
    R1 & R2 --> DB
    EVT -- "Spring events, after commit" --> M6
```

---

## 7. Class diagram (domain and services)

```mermaid
classDiagram
    direction LR

    class Review {
        Long id
        Long enrollmentId
        Long courseId
        Long userId
        Long rating
        String comment
        ReviewStatus status
        boolean active
        Long moderatedBy
        OffsetDateTime moderatedAt
        String rejectionReason
        OffsetDateTime createdAt
        OffsetDateTime updatedAt
    }
    class ReviewStatus {
        <<enumeration>>
        PENDING
        APPROVED
        REJECTED
    }
    class TrainerFeedbackRequest {
        Long id
        Long courseId
        Long trainerId
        FeedbackRequestStatus status
        String message
        OffsetDateTime opensAt
        OffsetDateTime closesAt
        OffsetDateTime closedAt
        +isOpenAt(Instant) boolean
        +effectiveStatus(Instant) FeedbackRequestStatus
        +close(OffsetDateTime)
    }
    class TrainerFeedbackSubmission {
        Long id
        Long requestId
        Long learnerId
        Integer overallRating
        Integer clarityRating
        Integer paceRating
        Integer helpfulnessRating
        Integer engagementRating
        String comment
    }
    class FeedbackRequestStatus {
        <<enumeration>>
        OPEN
        CLOSED
    }

    class ReviewService {
        +createReview(actor, enrolmentId, ReviewRequest) ReviewResponse
        +updateReview(actor, reviewId, ReviewRequest) ReviewResponse
        +deleteReview(actor, reviewId)
        +getMyReviews(actor) List
        +getEligibleEnrolments(actor) List
        +getCourseReviews(courseId, sort, page, size) PageResponse
        +getRatingSummary(courseId) RatingSummaryResponse
    }
    class ReviewModerationService {
        +getQueue(actor, status, page, size) PageResponse
        +getStats(actor) ModerationStatsResponse
        +approve(actor, reviewId) ReviewResponse
        +reject(actor, reviewId, RejectReviewRequest) ReviewResponse
    }
    class TrainerFeedbackService {
        +getMyCourses(actor) List
        +getCourseFeedback(actor, courseId, sort, page, size) CourseFeedbackResponse
    }
    class FeedbackRequestService {
        +getMyCourses(actor) List
        +create(actor, FeedbackRequestCreateRequest) TeachingFeedbackResponse
        +close(actor, requestId) TeachingFeedbackResponse
        +getMyRequests(actor) List
        +getResults(actor, requestId) TeachingFeedbackResponse
    }
    class FeedbackAnswerService {
        +getMyOpenRequests(actor) List
        +submit(actor, requestId, FeedbackSubmissionRequest) FeedbackThanksResponse
    }
    class TrainerInsightsService {
        +getInsights(actor, courseId, from, to, flaggedOnly) List
        +getTrainerDetail(actor, trainerId, courseId, from, to) TrainerInsightDetailResponse
    }

    class EnrollmentGateway {
        <<interface>>
        +findById(Long) Optional
        +findByUser(Long) List
    }
    class CourseGateway {
        <<interface>>
        +findById(Long) Optional
        +findActiveByTrainer(Long) List
        +findAllActive() List
        +findNames(Collection) Map
    }
    class ReviewerDirectory {
        <<interface>>
        +displayNames(Collection) Map
    }
    class FeedbackEnrollmentGateway {
        <<interface>>
        +isEnrolled(learnerId, courseId) boolean
        +enrolledCourseIds(learnerId) List
        +enrolledLearnerIds(courseId) List
    }
    class FeedbackPeopleDirectory {
        <<interface>>
        +find(Collection) Map
    }

    Review --> ReviewStatus
    TrainerFeedbackRequest --> FeedbackRequestStatus
    TrainerFeedbackRequest "1" o-- "0..*" TrainerFeedbackSubmission : answers

    ReviewService ..> Review
    ReviewService ..> EnrollmentGateway
    ReviewService ..> CourseGateway
    ReviewService ..> ReviewerDirectory
    ReviewModerationService ..> Review
    TrainerFeedbackService ..> CourseGateway
    FeedbackRequestService ..> TrainerFeedbackRequest
    FeedbackRequestService ..> CourseGateway
    FeedbackRequestService ..> FeedbackEnrollmentGateway
    FeedbackAnswerService ..> TrainerFeedbackSubmission
    FeedbackAnswerService ..> FeedbackEnrollmentGateway
    TrainerInsightsService ..> FeedbackPeopleDirectory
    TrainerInsightsService ..> CourseGateway
```

Events published after the service work (stable contracts for M6 and other modules):

| Event | When | Fields |
|---|---|---|
| `ReviewSubmittedEvent` | review written or edited | reviewId, enrolmentId, courseId, learnerId, rating, resubmitted, occurredAt |
| `ReviewModeratedEvent` | approved or rejected | reviewId, enrolmentId, courseId, courseName, learnerId, status, reason, moderatorId, occurredAt |
| `FeedbackRequestedEvent` | trainer opens a request | requestId, courseId, courseName, trainerId, message, closesAt, learnerIds, occurredAt |
