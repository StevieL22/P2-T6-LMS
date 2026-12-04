# M5 - Assessment Management: Diagrams (Mermaid)

GitHub renders these directly. To export pictures for slides, paste a block into https://mermaid.live.
Requirement ids (FR-M5-xx) are in `DOCS/M5-REQUIREMENTS.md`.

## 1. Use cases

Mermaid has no UML use-case diagram, so actors are the rounded boxes on the left and use cases the ovals.
Admin can do everything a trainer can, in **any** course.

```mermaid
flowchart LR
    Trainer([Trainer])
    Learner([Learner])
    Admin([Admin])

    subgraph M5["Assessment Management (M5)"]
        UC1((Create quiz<br/>FR-01))
        UC2((Edit draft<br/>FR-02))
        UC3((Publish / close /<br/>reopen / archive<br/>FR-03))
        UC4((Change settings<br/>FR-04))
        UC5((Delete quiz<br/>FR-05))
        UC6((View attempts<br/>FR-07))
        UC14((Add CODING<br/>question FR-14))
        UC7((List / view quizzes<br/>FR-06))
        UC8((Start or resume<br/>attempt FR-08))
        UC10((Submit answers<br/>FR-10))
        UC15((Run samples<br/>FR-15))
        UC13((View my history<br/>and results FR-13))
    end

    Trainer --- UC1 & UC2 & UC3 & UC4 & UC5 & UC6 & UC7
    Admin --- UC1 & UC3 & UC5 & UC6
    Learner --- UC7 & UC8 & UC10 & UC13
    UC1 -.->|extends| UC14
    UC8 -.->|includes| UC10
    UC10 -.->|extends| UC15
```

## 2. Activity - a learner takes a quiz

```mermaid
flowchart TD
    A([Learner opens the quiz page]) --> B{Enrolled in the course?}
    B -- no --> X1[403 NOT_ENROLLED] --> Z([End])
    B -- yes --> C{Attempt IN_PROGRESS<br/>and still in time?}
    C -- yes --> R[Resume it: same attempt,<br/>same deadline] --> E
    C -- no --> D{PUBLISHED and<br/>before due date?}
    D -- no --> X2[409 not accepting attempts<br/>'This quiz is closed'] --> Z
    D -- yes --> M{Attempts used < max?}
    M -- no --> X3[409 MAX_ATTEMPTS_REACHED<br/>'No attempts left'] --> Z
    M -- yes --> S[Start attempt n+1<br/>server sets the deadline] --> E
    E[Answer questions<br/>countdown shows server deadline] --> F{CODING question?}
    F -- yes --> G[Write code, optionally<br/>Run samples] --> H
    F -- no --> H[Submit<br/>or timer reaches 0 = auto submit]
    H --> T{Before deadline<br/>+ 30 s grace?}
    T -- no --> X4[Attempt EXPIRED<br/>409 ATTEMPT_TIME_EXPIRED] --> Z
    T -- yes --> K[Server grades:<br/>choice = right option points<br/>CODING = points x passed / total]
    K --> P[Score = earned x 100 / total, rounded down<br/>passed = score >= pass mark]
    P --> V[Show result: score, pass/fail,<br/>my answers right/wrong, tests passed]
    V --> Q{Attempts left and quiz open?}
    Q -- yes --> W[Reattempt button] --> C
    Q -- no --> Z
```

## 3. Class diagram (backend module)

```mermaid
classDiagram
    direction LR

    class AssessmentController {
        +create(courseId, CreateAssessmentRequest)
        +listForCourse(courseId)
        +getById(id)
        +updateDraft(id, request)
        +updateSettings(id, request)
        +publish(id)
        +close(id)
        +reopen(id)
        +archive(id)
        +delete(id)
    }
    class AttemptController {
        +start(assessmentId)
        +submit(attemptId, SubmitAttemptRequest)
        +runSamples(attemptId, questionId, RunCodeRequest)
        +myAttempts(assessmentId)
        +getAttempt(attemptId)
        +attemptsForAssessment(id, page, size)
    }
    class CurrentUserProvider {
        <<interface>>
        +currentUser() CurrentUser
    }
    class JwtCurrentUserProvider
    class AssessmentService
    class AttemptService
    class CodingGrader {
        +grade(Question, code) GradedCode
        +runSamples(Question, code) RunSamplesResponse
    }
    class GradingCalculator {
        +grade(earned, total, passingScore)$ Grade
    }
    class CodeRunner {
        <<interface>>
        +run(language, code, inputs) CodeRunResult
    }
    class ProcessJavaCodeRunner
    class CourseGateway {
        <<interface>>
        +findCourse(courseId)
    }
    class LearnerEnrollmentGateway {
        <<interface>>
        +isActivelyEnrolled(userId, courseId)
    }
    class JdbcCourseGateway
    class JdbcLearnerEnrollmentGateway
    class AssessmentRepository {
        <<JpaRepository>>
    }
    class AttemptRepository {
        <<JpaRepository>>
    }
    class AssessmentMapper
    class AttemptMapper

    class Assessment {
        Long id
        Long courseId
        String title
        Long passingScore
        Long maxAttempts
        Long timeLimitMinutes
        OffsetDateTime dueAt
        AssessmentStatus status
        boolean active
        +getTotalPoints() long
        +acceptsNewAttempts(now) boolean
    }
    class Question {
        Long id
        String prompt
        QuestionType questionType
        Long points
        Long position
        CodeLanguage language
        String starterCode
        +isCoding() boolean
    }
    class QuestionOption {
        Long id
        String optionText
        boolean correct
        Long position
    }
    class QuestionTestCase {
        Long id
        String input
        String expectedOutput
        boolean sample
        Long position
    }
    class Attempt {
        Long id
        Long userId
        Long attemptNumber
        AttemptStatus status
        OffsetDateTime startedAt
        OffsetDateTime deadlineAt
        Long score
        Boolean passed
    }
    class AttemptAnswer {
        Long id
        Long questionId
        Long selectedOptionId
        String codeAnswer
        Long testsPassed
        Long testsTotal
        boolean correct
        Long pointsAwarded
    }

    AssessmentController --> AssessmentService
    AssessmentController --> CurrentUserProvider
    AttemptController --> AttemptService
    AttemptController --> CurrentUserProvider
    JwtCurrentUserProvider ..|> CurrentUserProvider
    AssessmentService --> AssessmentRepository
    AssessmentService --> CourseGateway
    AssessmentService --> LearnerEnrollmentGateway
    AssessmentService --> AssessmentMapper
    AttemptService --> AttemptRepository
    AttemptService --> AssessmentRepository
    AttemptService --> LearnerEnrollmentGateway
    AttemptService --> CodingGrader
    AttemptService --> GradingCalculator
    AttemptService --> AttemptMapper
    CodingGrader --> CodeRunner
    ProcessJavaCodeRunner ..|> CodeRunner
    JdbcCourseGateway ..|> CourseGateway
    JdbcLearnerEnrollmentGateway ..|> LearnerEnrollmentGateway
    AssessmentRepository ..> Assessment
    AttemptRepository ..> Attempt

    Assessment "1" *-- "1..50" Question
    Question "1" *-- "0..6" QuestionOption
    Question "1" *-- "0..20" QuestionTestCase
    Attempt "*" --> "1" Assessment
    Attempt "1" *-- "*" AttemptAnswer
```

Layers: **presentation** (controllers, `AssessmentExceptionHandler`) -> **application** (services, DTOs, mappers)
-> **repository** (JPA + JDBC gateways) -> **domain** (entities, enums). Controllers only use DTOs, never entities.

## 4. ERD (my tables; V1 + V5_1 + V5_2 + V5_3, schema `monolith`)

```mermaid
erDiagram
    COURSE ||--o{ ASSESSMENT : "has (course module)"
    USER ||--o{ ATTEMPT : "makes (identity module)"
    ASSESSMENT ||--|{ QUESTION : contains
    QUESTION ||--o{ QUESTION_OPTION : "has (choice)"
    QUESTION ||--o{ QUESTION_TEST_CASE : "has (CODING)"
    ASSESSMENT ||--o{ ATTEMPT : "is taken in"
    ATTEMPT ||--o{ ATTEMPT_ANSWER : records
    QUESTION ||--o{ ATTEMPT_ANSWER : "is answered by"
    QUESTION_OPTION |o--o{ ATTEMPT_ANSWER : "chosen in"

    ASSESSMENT {
        bigint assessment_id PK
        bigint course_id FK
        varchar title
        varchar description
        bigint passing_score "0-100"
        bigint max_attempts "> 0"
        bigint time_limit_minutes "null or > 0"
        timestamptz due_at
        varchar status "DRAFT PUBLISHED CLOSED ARCHIVED"
        boolean is_active "soft delete"
        timestamptz published_at
        bigint created_by
        bigint updated_by
        timestamptz created_at
        timestamptz updated_at
    }
    QUESTION {
        bigint question_id PK
        bigint assessment_id FK
        varchar prompt
        varchar question_type "SINGLE_CHOICE TRUE_FALSE CODING"
        bigint points "> 0"
        bigint position "UNIQUE per assessment"
        varchar language "JAVA, required iff CODING"
        varchar starter_code
    }
    QUESTION_OPTION {
        bigint option_id PK
        bigint question_id FK
        varchar option_text
        boolean is_correct
        bigint position "UNIQUE per question"
    }
    QUESTION_TEST_CASE {
        bigint test_case_id PK
        bigint question_id FK
        varchar input
        varchar expected_output
        boolean is_sample
        bigint position "UNIQUE per question"
    }
    ATTEMPT {
        bigint attempt_id PK
        bigint assessment_id FK
        bigint user_id FK
        bigint attempt_number "UNIQUE per assessment+user"
        varchar status "IN_PROGRESS SUBMITTED EXPIRED"
        timestamptz started_at
        timestamptz deadline_at
        bigint score "0-100"
        bigint earned_points
        bigint total_points
        boolean passed
        timestamptz submitted_at
    }
    ATTEMPT_ANSWER {
        bigint answer_id PK
        bigint attempt_id FK
        bigint question_id FK
        bigint selected_option_id FK "XOR code_answer"
        varchar code_answer
        bigint tests_passed
        bigint tests_total
        boolean is_correct
        bigint points_awarded
    }
```

Database rules worth mentioning: a partial unique index allows only **one IN_PROGRESS attempt** per learner + quiz;
`(question_id, selected_option_id)` references `question_option` so an option of another question is impossible;
an answer has an option **or** code, never both; SUBMITTED attempts must have their points.

## 5. Sequence - a learner submits an attempt

```mermaid
sequenceDiagram
    autonumber
    actor L as Learner
    participant UI as React - TakeQuiz
    participant SVC as assessment-service.ts
    participant SEC as Security chain (JWT)
    participant C as AttemptController
    participant S as AttemptService
    participant R as AttemptRepository
    participant G as CodingGrader / CodeRunner
    participant DB as PostgreSQL

    L->>UI: Click "Submit answers" (or timer reaches 0)
    UI->>SVC: submitAttempt(attemptId, answers)
    SVC->>SEC: POST /api/v1/attempts/{id}/submit + Bearer token
    SEC->>SEC: verify HS256 signature, issuer, expiry; role LEARNER?
    alt token missing/invalid
        SEC-->>UI: 401 UNAUTHENTICATED
    else not a learner
        SEC-->>UI: 403 ACCESS_DENIED
    end
    SEC->>C: submit(attemptId, @Valid request)
    C->>C: CurrentUserProvider -> CurrentUser(userId, LEARNER)
    C->>S: submit(attemptId, request, user)  [@Transactional]
    S->>R: findById(attemptId)
    R->>DB: SELECT attempt (+ assessment, questions)
    DB-->>R: rows
    R-->>S: Attempt
    S->>S: owner? IN_PROGRESS? before deadline + 30 s?
    alt time is up
        S->>DB: status = EXPIRED (kept: noRollbackFor)
        S-->>UI: 409 ATTEMPT_TIME_EXPIRED
    end
    S->>S: check every answer (question of this quiz, once, option of that question)
    opt CODING answers
        S->>G: grade(question, code)
        G->>G: javac once, then one java process per test case (timeout, -Xmx, no env)
        G-->>S: testsPassed / testsTotal / points
    end
    S->>S: GradingCalculator: score = earned*100/total (rounded down), passed = score >= pass mark
    S->>S: attempt.addAnswer(...), status = SUBMITTED, submittedAt = now
    S-->>C: AttemptResultResponse (AttemptMapper - no correct options)
    C-->>SVC: 200 JSON
    Note over S,DB: on commit Hibernate flushes: UPDATE attempt, INSERT attempt_answer
    SVC-->>UI: AttemptResult
    UI-->>L: Score, Passed/Failed, my answers right/wrong, "Reattempt" if attempts left
```

## 6. State diagram - quiz status

```mermaid
stateDiagram-v2
    [*] --> DRAFT : create (trainer/admin)
    DRAFT --> DRAFT : edit questions (PUT)
    DRAFT --> PUBLISHED : publish [has questions, due date not passed]
    PUBLISHED --> CLOSED : close
    CLOSED --> PUBLISHED : reopen [due date not passed]
    PUBLISHED --> ARCHIVED : archive
    CLOSED --> ARCHIVED : archive
    ARCHIVED --> [*]

    note right of DRAFT
        Hidden from learners (404).
        Only state where questions can change.
    end note
    note right of PUBLISHED
        Learners can start attempts
        until the due date passes
        (then it acts like CLOSED).
    end note
    note right of CLOSED
        Learners see it and their results,
        but cannot start new attempts.
    end note
```

Soft delete (`DELETE`) is possible in any state: `is_active = false`, hidden everywhere, attempts kept.

### Attempt status

```mermaid
stateDiagram-v2
    [*] --> IN_PROGRESS : start (deadline = start + time limit)
    IN_PROGRESS --> IN_PROGRESS : start again = resume
    IN_PROGRESS --> SUBMITTED : submit before deadline + 30 s
    IN_PROGRESS --> EXPIRED : submit / start after deadline + 30 s
    SUBMITTED --> [*]
    EXPIRED --> [*]
```
