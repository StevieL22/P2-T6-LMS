# M5 - Assessment Management: Requirements and traceability

Owner: Bhavik Panchal (branch `feature-m5`). Package `com.revature.lms.assessment`, frontend `src/app/assessments`.
Every requirement below lists its acceptance criteria (AC) and the automated tests that prove it.

**Where the tests are** (backend: `backend/src/test/java/com/revature/lms/assessment/...`,
frontend: `frontend/src/tests/assessments/...`, E2E: `frontend/cypress/e2e/assessments.cy.ts`,
API: `DOCS/postman/M5-Assessment.postman_collection.json`):

| Short name | Test class | Kind |
|---|---|---|
| FlowIT | `integration/AssessmentFlowIntegrationTest` | Integration (`@SpringBootTest`, real JWTs, H2) |
| SecIT | `integration/AssessmentSecurityIntegrationTest` | Integration |
| RulesIT | `integration/AssessmentRulesIntegrationTest` | Integration |
| CodingIT | `integration/CodingFlowIntegrationTest` | Integration (real code runner) |
| PgIT | `integration/AssessmentFlowPostgresIntegrationTest` | Integration on PostgreSQL (needs POSTGRES_PASSWORD) |
| AS | `application/service/AssessmentServiceTest` | Unit (Mockito) |
| ATS | `application/service/AttemptServiceTest` | Unit |
| CQ | `application/service/CodingQuestionsTest` | Unit |
| CG | `application/service/CodingGraderTest` | Unit |
| GC | `application/service/GradingCalculatorTest` | Unit |
| Runner | `coding/ProcessJavaCodeRunnerTest`, `coding/ProcessJavaCodeRunnerEdgeCasesTest` | Unit (real `javac`/`java`) |
| AC-Web | `presentation/AssessmentControllerTest` | MockMvc (`@WebMvcTest`) |
| AT-Web | `presentation/AttemptControllerTest`, `presentation/CodingEndpointsTest` | MockMvc |
| SecWeb | `config/AssessmentSecurityTest`, `security/JwtCurrentUserProviderTest`, `security/AssessmentJwtDecodersTest` | MockMvc / unit |
| Repo | `repository/AssessmentRepositoryTest`, `AttemptRepositoryTest`, `AssessmentJdbcGatewaysTest` | `@DataJpaTest` (H2) |
| Schema | `repository/AssessmentSchemaPostgresTest` | Flyway + PostgreSQL |
| FE-* | Jest + Testing Library suites (file names below) | Frontend unit/component |
| E2E | `cypress/e2e/assessments.cy.ts` | Cypress, mock mode |
| PM | Postman folder number | API tests |

---

## 1. Functional requirements

### Trainer - build and manage quizzes

#### FR-M5-01 Create a quiz
*As a trainer, I want to create a quiz for my course with questions and options, so that my learners can be assessed.*
- AC1 `POST /api/v1/courses/{courseId}/assessments` by the course's trainer (or an admin) returns **201** with a
  `Location` header; the quiz starts as **DRAFT**.
- AC2 Each choice question has 2-6 options and **exactly one** correct option; TRUE_FALSE has exactly 2.
- AC3 Missing/invalid fields -> **400 VALIDATION_FAILED** with `fieldErrors`; broken rules -> **400 INVALID_QUESTION**.
- AC4 Optional time limit (1-600 min) and due date (must be in the future, else 400 INVALID_SETTINGS).
- Tests: FlowIT `trainerCreatesAndPublishes_learnerTakesIt_bothSeeTheResults`; RulesIT `anInvalidQuizIs400WithFieldErrors`;
  AS `courseTrainerCreatesDraftQuizWithQuestionsAndOptions`, `questionWithNoCorrectOptionIsRejected`,
  `questionWithTwoCorrectOptionsIsRejected`, `trueFalseQuestionMustHaveExactlyTwoOptions`, `timeLimitAndDueDateAreStored`,
  `dueDateInThePastIsRejected`; AC-Web `trainerCreatesAQuizAndGets201WithItsLocation`,
  `blankTitleAndMissingQuestionsAre400WithFieldErrors`, `passingScoreAbove100IsRejected`;
  FE `QuizBuilderForm.test.tsx`, `assessments-mock.test.ts` ("creating and editing"); E2E "trainer creates and publishes"; PM 1.

#### FR-M5-02 Edit a draft
*As a trainer, I want to change a draft's questions before publishing, so that I can fix mistakes.*
- AC1 `PUT /api/v1/assessments/{id}` replaces title, settings and all questions while the quiz is **DRAFT**.
- AC2 Editing a non-draft -> **409 ASSESSMENT_NOT_EDITABLE**.
- Tests: FlowIT `theTrainerCanEditADraftAndChangeSettingsAfterPublishing`; AS `courseTrainerReplacesTitleSettingsAndAllQuestionsOfADraft`,
  `editedQuestionsFollowTheSameRules`; Repo `replacingAllQuestionsOfADraftWorksWhenOldOnesAreFlushedFirst`;
  AC-Web `editADraftWithPut`, `editingAPublishedQuizIs409`; FE `QuizBuilderForm.test.tsx` ("edit a draft"); PM 1.

#### FR-M5-03 Quiz lifecycle (publish, close, reopen, archive)
*As a trainer, I want to publish, close, reopen and archive a quiz, so that I control when learners can take it.*
- AC1 DRAFT -publish-> PUBLISHED -close-> CLOSED -reopen-> PUBLISHED; PUBLISHED/CLOSED -archive-> ARCHIVED.
- AC2 Any other move -> **409 INVALID_STATUS_TRANSITION**; publish needs >= 1 question; publish/reopen blocked
  while the due date is in the past.
- Tests: RulesIT `wrongLifecycleStepsAre409`, `aClosedQuizTakesNoNewAttempts_reopeningAllowsThemAgain`,
  `afterTheDueDateNoNewAttempts_andReopeningIsBlockedUntilTheDateChanges`; AS `courseTrainerPublishesADraft`,
  `aQuizWithoutQuestionsCannotBePublished`, `aQuizWhoseDueDateHasPassedCannotBePublished`,
  `courseTrainerClosesAPublishedQuiz`, `courseTrainerReopensAClosedQuiz`,
  `reopeningWithADueDateInThePastIsAConflictUntilTheDateIsMoved`; FE `AssessmentViews.test.tsx`
  ("LifecycleActions offers only the allowed moves"); PM 1, 4.

#### FR-M5-04 Change settings
*As a trainer, I want to change max attempts, time limit and due date after publishing, so that I can adjust a running quiz.*
- AC1 `PATCH /api/v1/assessments/{id}/settings` works in DRAFT/PUBLISHED/CLOSED, not ARCHIVED (409).
- AC2 `null` clears the time limit/due date; lowering max attempts never deletes attempts.
- Tests: FlowIT `theTrainerCanEditADraftAndChangeSettingsAfterPublishing`; AS `sendingNullClearsTheTimeLimitAndTheDueDate`,
  `loweringMaxAttemptsOnlyChangesTheSettingAndNeverTouchesAttempts`, `archivedQuizCannotBeChanged`;
  ATS `afterTheTrainerLowersMaxAttemptsNoNewAttemptsButOldOnesStay`; AC-Web `changeSettings`, `settingsNeedMaxAttempts`;
  FE `AssessmentViews.test.tsx` ("SettingsForm"); PM 1.

#### FR-M5-05 Soft delete
*As a trainer, I want to delete a quiz without losing learners' results.*
- AC1 `DELETE /api/v1/assessments/{id}` -> **204**; the quiz is then 404 for everyone and not listed.
- AC2 The row stays (`is_active = false`) and its attempts are kept.
- Tests: RulesIT `aSoftDeletedQuizDisappears_butItsAttemptsAreKept`; PgIT `securityAndSoftDeleteWorkOnPostgres`;
  AS `adminCanDelete`, `alreadyDeletedQuizIsNotFound`; Repo `findByIdAndActiveTrueHidesSoftDeletedAssessments`;
  AC-Web `softDeleteIs204`; PM 4.

#### FR-M5-06 List and view quizzes (role-aware)
*As a trainer I see all my course's quizzes with answers; as a learner I see only what I may take.*
- AC1 `GET /api/v1/courses/{courseId}/assessments`: trainer/admin see all active quizzes incl. drafts;
  enrolled learners see PUBLISHED and CLOSED only, with `acceptingAttempts`.
- AC2 `GET /api/v1/assessments/{id}`: DRAFT/ARCHIVED/deleted -> **404** for learners (they can't discover them).
- Tests: FlowIT (steps 2 and 4); RulesIT `aDraftIs404ForLearners`, `anArchivedQuizIsHiddenFromLearners`,
  `anUnknownCourseOrQuizIs404`; AS `courseTrainerSeesAllActiveQuizzesIncludingDrafts`,
  `enrolledLearnerSeesPublishedAndClosedQuizzesOnly`, `publishedQuizPastItsDueDateIsListedButNotAcceptingAttempts`;
  Repo `findByCourseAndStatusInReturnsOnlyTheRequestedStatusesForLearners`; FE `AssessmentViews.test.tsx`
  ("AssessmentList", "AssessmentDetail"); PM 1, 3.

#### FR-M5-07 Trainer sees attempts
*As a trainer, I want to see every learner's attempts at my quiz, so that I can follow progress.*
- AC1 `GET /api/v1/assessments/{id}/attempts?page=0&size=20` (size max 100) -> page
  `{content, page, size, totalElements, totalPages}`, newest first; course trainer/admin only.
- AC2 `GET /api/v1/attempts/{id}` works for the course trainer/admin.
- Tests: FlowIT (step 9); SecIT `anotherCoursesTrainerCannotSeeOrManageTheQuiz`; ATS
  `courseTrainerSeesEveryLearnersAttemptsOnePageAtATime`, `learnersAndOtherTrainersAreForbidden`;
  AT-Web `trainerListIsPagedNewestFirst`, `pageSizeOver100OrNegativePageIs400`; Repo `trainerViewPagesAllAttemptsNewestFirst`;
  FE `AssessmentViews.test.tsx` ("AttemptsTable (trainer)"); E2E; PM 4.

### Learner - take quizzes

#### FR-M5-08 Start or resume an attempt
*As a learner, I want to start a quiz and come back to it if I leave, without losing an attempt.*
- AC1 `POST /api/v1/assessments/{id}/attempts` -> **201** (new, attempt number n+1, server deadline = start + limit)
  or **200** with `resumed: true` and the SAME attempt if one is IN_PROGRESS and in time.
- AC2 Only learners with an ACTIVE enrolment; only PUBLISHED quizzes before their due date.
- Tests: FlowIT (steps 5-6); RulesIT `onlyOneAttemptInProgress_startingAgainResumesTheSameAttempt`,
  `anOpenAttemptPastItsDeadlineIsExpiredWhenTheLearnerStartsAgain`; ATS `enrolledLearnerStartsTheirFirstAttempt`,
  `pressingStartAgainResumesTheOpenAttemptInsteadOfUsingAnotherOne`, `timeLimitSetsTheDeadlineFromTheServerClock`,
  `twoStartsAtTheSameMomentAreStoppedByTheDatabaseAndReportedAsAConflict`; Schema
  `databaseAllowsOnlyOneInProgressAttemptPerLearnerAndQuiz`; FE `ResumeAttempt.test.tsx`, `TakeQuiz.test.tsx`,
  `attempt-availability.test.ts`; E2E; PM 3.

#### FR-M5-09 Max attempts
- AC1 When attempts used (any status) >= max -> **409 MAX_ATTEMPTS_REACHED**; other learners are unaffected.
- Tests: RulesIT `afterTheLastAllowedAttemptTheNextStartIs409`; PgIT `theWholeFlowWorksOnPostgres`;
  ATS `maxAttemptsReachedIsAConflict`; AT-Web `noAttemptsLeftIs409`; FE `attempt-availability.test.ts`,
  `AssessmentViews.test.tsx` ("AssessmentDetail - learner"); PM 3.

#### FR-M5-10 Submit and grade
*As a learner, I want my answers graded immediately with a score and pass/fail.*
- AC1 `POST /api/v1/attempts/{id}/submit` -> **200** with earned/total points, score = earned*100/total **rounded down**,
  passed = score >= pass mark. Unanswered questions score 0; an empty list is allowed.
- AC2 Answers must belong to this quiz, once per question, option of that question -> else **400 INVALID_ANSWER**.
- AC3 Submitting twice -> **409 ATTEMPT_NOT_IN_PROGRESS**.
- Tests: FlowIT `trainerCreatesAndPublishes_learnerTakesIt_bothSeeTheResults`, `scoresAreRoundedDownAndThePassMarkIsInclusive`,
  `unansweredQuestionsScoreZero`; RulesIT `submittingTwiceIs409`, `anOptionFromAnotherQuestionIs400`; ATS
  `allCorrectAnswersScore100AndPass`, `wrongAnswerEarnsNoPointsAndBelowThePassMarkFails`,
  `answeringTheSameQuestionTwiceIsRejected`, `optionThatBelongsToAnotherQuestionIsRejected`; GC; FE `TakeQuiz.test.tsx`; E2E; PM 3.

#### FR-M5-11 Time limit enforced by the server
- AC1 The deadline is set by the server at start; submit is accepted until deadline + **30 s grace**.
- AC2 Later -> **409 ATTEMPT_TIME_EXPIRED**, the attempt is saved as **EXPIRED** (kept despite the error) and counts as used.
- Tests: RulesIT `submittingAfterTheDeadlineIs409AndTheAttemptStaysExpired`, `submittingWithinTheGracePeriodIsAccepted`;
  PgIT `anExpiredAttemptIsCommittedAsExpiredOnPostgres`; ATS `submittingAfterTheDeadlineIsRejectedAndTheAttemptIsMarkedExpired`,
  `theExpiredMarkIsSavedEvenThoughAnErrorIsReturned`, `submittingWithinTheGracePeriodAfterTheDeadlineIsAccepted`;
  FE `AssessmentAtoms.test.tsx` ("CountdownTimer"), `TakeQuiz.test.tsx`.

#### FR-M5-12 No new attempts when CLOSED or past due
- AC1 CLOSED or past its due date -> **409 ASSESSMENT_NOT_ACCEPTING_ATTEMPTS**; learners still see it (results).
- Tests: RulesIT `aClosedQuizTakesNoNewAttempts_reopeningAllowsThemAgain`,
  `afterTheDueDateNoNewAttempts_andReopeningIsBlockedUntilTheDateChanges`; ATS `closedQuizDoesNotAcceptNewAttempts`,
  `publishedQuizPastItsDueDateDoesNotAcceptNewAttempts`; FE `attempt-availability.test.ts`; PM 4.

#### FR-M5-13 Attempt history and results
*As a learner, I want to see my previous attempts and results.*
- AC1 `GET /api/v1/assessments/{id}/attempts/me` -> my attempts, oldest first; `GET /api/v1/attempts/{id}` -> mine only.
- AC2 Results show whether MY answer was right, never which option was correct.
- Tests: FlowIT (steps 7-8); SecIT `learnersNeverReceiveTheCorrectAnswers`; ATS `learnerSeesTheirOwnAttempt`,
  `theResultSaysWhetherEachAnswerWasRightButNeverRevealsTheCorrectOption`; Repo `learnerHistoryIsOrderedByAttemptNumber`;
  FE `AssessmentViews.test.tsx` ("AttemptHistory (learner)"), `AssessmentPages.test.tsx` (results page); E2E; PM 3.

### CODING questions

#### FR-M5-14 Create CODING questions
*As a trainer, I want Java coding questions checked by test cases, some of them hidden.*
- AC1 Type `CODING`: language JAVA, optional starter code, 1-20 test cases (stdin -> expected stdout), >= 1 **sample**; no options.
- AC2 Only when `assessment.coding.enabled=true` (dev profile); otherwise **400 INVALID_QUESTION** "...not enabled".
- Tests: CodingIT `trainerAddsTests_learnerRunsSamples_submitGetsPartialCredit`; RulesIT
  `codingQuestionsAreRefusedWhileCodingIsSwitchedOff`; CQ `aCodingQuestionIsSavedWithLanguageStarterCodeAndOrderedTestCases`,
  `aCodingQuestionNeedsTestCasesIncludingASample`, `codingQuestionsAreRefusedWhenCodingIsDisabled`;
  Repo `aCodingQuestionIsSavedWithItsTestCasesInOrder`; Schema `databaseRejectsACodingQuestionWithoutALanguage`;
  FE `CodingQuestions.test.tsx` ("QuizBuilderForm - CODING questions"); PM 5.

#### FR-M5-15 Run samples, then submit code
*As a learner, I want to try my code on the samples before submitting; the server grades it on all tests.*
- AC1 `POST /api/v1/attempts/{id}/questions/{qid}/run` runs the SAMPLE tests only, for the owner of an open attempt.
- AC2 On submit ALL tests run: points = question points * passed / total (rounded down); "correct" only if all pass.
- AC3 Learners get samples + a COUNT of hidden tests; results show counts only - hidden inputs/outputs are never sent.
- Tests: CodingIT (both tests); CQ `theServerRunsAllTestsAndAwardsPartialPoints`, `learnersSeeTheStarterCodeAndSampleTestsButNeverTheHiddenOnes`,
  `onlyTheLearnerWhoOwnsTheAttemptMayRunCode`; CG `pointsArePointsTimesPassedOverTotalRoundedDown`,
  `runSamplesRunsOnlyTheSampleCasesAndShowsTheirDetails`; AT-Web `aLearnersJsonHasSampleTestsButNoTestCasesKey`;
  FE `CodingQuestions.test.tsx` ("TakeQuiz - CODING questions", "AttemptResultView - CODING answers"); PM 5.

#### FR-M5-16 Safe code runner
- AC1 Compile once; one SEPARATE `java` process per test case, started without a shell; environment emptied.
- AC2 Limits: ~5 s per run (killed), `-Xmx128m`, 64 KB output, 2 runs at once (else **503 CODE_RUNNER_BUSY**); temp folder deleted.
- Tests: Runner `anEndlessLoopIsStoppedAtTheTimeout`, `tooMuchOutputIsCutOff`, `theProgramSeesNoEnvironmentVariables`,
  `theJavaCommandHasAHeapLimitAndNoShell`, `theTemporaryFolderIsDeletedAfterEachRun`, `whenEveryRunSlotIsTakenTheCallerGetsBusy`.

---

## 2. Non-functional requirements

| ID | Requirement | Proof |
|---|---|---|
| NFR-M5-01 Security - authentication | Every endpoint needs a valid HS256 JWT (Identity module format: `sub` = user id, `role` claim, issuer, expiry). Missing/invalid/expired -> **401 UNAUTHENTICATED** in the standard error JSON. | SecIT `noTokenIs401WithTheErrorJson`, `aTokenSignedWithAnotherKeyIs401`, `anExpiredTokenIs401`; SecWeb (11 token cases); PM 0 |
| NFR-M5-02 Security - authorisation | Role rules in the security chain (manage = TRAINER/ADMIN, take = LEARNER) -> **403 ACCESS_DENIED**; ownership in the service: course trainer (**NOT_COURSE_OWNER**), enrolment (**NOT_ENROLLED**), attempt owner (**NOT_ATTEMPT_OWNER**). | SecIT (all); AS/ATS "...IsForbidden" tests; PM 2 |
| NFR-M5-03 Security - no answer leaks | Learner JSON never contains `correct` flags or hidden test cases (field omitted, not just null). | SecIT `learnersNeverReceiveTheCorrectAnswers`; CodingIT; AC-Web `learnerViewOfAQuizHasNoCorrectFieldAtAll` |
| NFR-M5-04 Security - errors | Errors never leak stack traces; 500 -> `INTERNAL_ERROR` + `traceId` (X-Trace-Id echoed). | AC-Web `unexpectedErrorsAre500WithoutLeakingDetails`, `traceIdFromTheCallerIsEchoedSoLogsCanBeMatched` |
| NFR-M5-05 Timing | Time limits use the server clock only; 30 s grace for network delay; deadline frozen at start. | RulesIT time tests; ATS `timeLimitSetsTheDeadlineFromTheServerClock` |
| NFR-M5-06 Data integrity | DB constraints back the rules: one IN_PROGRESS per learner+quiz, unique attempt numbers, option belongs to question, option XOR code. | Schema (13 tests); PgIT |
| NFR-M5-07 Coverage | Backend >= 80% lines, service layer >= 85% (JaCoCo); frontend >= 70%. | See `DOCS/M5-COMMIT-QUEUE-2.md` results (backend module ~97%, services 100%, frontend ~96% lines) |
| NFR-M5-08 API docs | Every endpoint in Swagger (`/swagger-ui.html`) with the `bearerAuth` scheme and error responses. | `AssessmentOpenApiTest` (4 tests) |
| NFR-M5-09 Merge safety | Code only in `com.revature.lms.assessment`; migrations V5_x only; own bean names (`assessmentClock`, `assessmentCodeRunner`). | Code review; `AssessmentOpenApiTest` context start |

---

## 3. Known limitations

1. **Code runs without a container sandbox.** Learner code runs as the server's OS user in a separate JVM with
   timeout, heap, output and concurrency limits and an empty environment - but it could still read files the server
   user can read or open network connections. That's why coding is enabled only in the dev profile.
   Replace `ProcessJavaCodeRunner` with a real sandbox (container per run) behind the same `CodeRunner` interface
   before shared/production use.
2. **405 has an empty body.** A wrong HTTP method (e.g. `DELETE /api/v1/attempts/1/submit`) returns 405 without the
   standard error JSON: Spring rejects it before a controller is chosen, so the controller-scoped
   `AssessmentExceptionHandler` never runs (`ExceptionHandlerEdgeCasesTest.aWrongHttpMethodIs405` documents this).
3. **M1's login is not merged.** The module accepts tokens in M1's format, but there is no login page yet: the
   frontend uses a dev "View as: Trainer | Learner" switch (`services/assessment-session.ts`) and mock mode, and
   Postman signs its own test tokens from the shared secret.
4. Courses/enrolments are read through my own JDBC gateways (other modules' tables); there's no course or
   enrolment UI in M5.
5. Code is run inside the submit request; a quiz with many coding questions makes submit take a few seconds.
