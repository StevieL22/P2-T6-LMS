# M5 commit queue (work done while Bhavik was away, Dec 4)

## RESULTS (final runs, after all 8 commits' changes)

| Suite | Result |
|---|---|
| Backend `.\mvnw.cmd verify` | **BUILD SUCCESS** - Tests run: **344**, Failures 0, Errors 0, Skipped 11 |
| Skipped 11 | `AssessmentSchemaPostgresTest` (Postgres-only) - **POSTGRES_PASSWORD was not set, so it did not run**. 3 of its tests are new (V5_3). Please run it in your PowerShell. |
| Backend coverage (JaCoCo) | project **95.4%** lines (the 0.951 gate passes), assessment module **97.5%**, assessment services **100%** |
| Frontend `npm run test:coverage` | **17 suites / 241 tests passed** |
| Frontend coverage | **95.1% statements / 96.3% lines** (86.4% branches) |
| `tsc --noEmit` / `eslint` | clean / "No issues found" |
| `frontend/package-lock.json` | unchanged (nothing to restore) |
| `git fetch` | `origin/develop` unchanged since Nov 25; no branch has a `V5_3` migration -> no conflicts |

---

## How to commit (important: use the patches)

Several files change in more than one commit (e.g. `TakeQuiz.tsx` in 2, 3 and 7), so a plain
`git add <file>` would put later changes into an earlier commit. Each commit therefore has a ready
**patch** in `.git/m5-queue/` (inside `.git`, so it is never committed). `git apply --cached` stages
**exactly** that commit's changes, without touching your files on disk.

For each commit below, in order, from the repo root in PowerShell:

```powershell
git apply --cached .git/m5-queue/NN-name.patch
git status          # check: only the listed files are staged
git commit -m "message"
```

I replayed all 8 patches onto HEAD (be86072) and the result is identical to the working tree.
After commit 8, `git status` should only show `DOCS/M5-COMMIT-QUEUE.md` (this file - commit it last
or not at all). The file lists are for checking what each patch contains; the `git add` lines only
work for files that aren't changed again in a later commit, so use the patch.

---

### 1. Task A - red

```powershell
git apply --cached .git/m5-queue/01-A-red.patch
git commit -m "M5 test(red): resume bug - Resume shows the IN_PROGRESS attempt (not the old result); history shows Resume for open attempts"
```
Files (tests only): `frontend/src/tests/assessments/ResumeAttempt.test.tsx`

### 2. Task A - green

```powershell
git apply --cached .git/m5-queue/02-A-green.patch
git commit -m "M5 fix(green): resume bug - fresh attempt state per visit (keyed by attemptId), Resume link in attempt history"
```
Files (code only):
- `frontend/src/components/organisms/AttemptHistory/AttemptHistory.tsx`
- `frontend/src/components/organisms/TakeQuiz/TakeQuiz.tsx`
- `frontend/src/hooks/useAssessmentResource.ts`
- `frontend/src/services/attempt-availability.ts`

### 3. Task B - restyle like M1 (no behaviour change, all tests stay green)

```powershell
git apply --cached .git/m5-queue/03-B-style.patch
git commit -m "M5 style(frontend): match M1's look - navy primary buttons, white cards, segmented Trainer|Learner tabs, pill badges, stat cards, M1 table headers"
```
Files:
- `"frontend/src/app/assessments/[assessmentId]/attempts/page.tsx"`
- `"frontend/src/app/assessments/[assessmentId]/edit/page.tsx"`
- `"frontend/src/app/assessments/[assessmentId]/page.tsx"`
- `"frontend/src/app/assessments/[assessmentId]/results/[attemptId]/page.tsx"`
- `"frontend/src/app/assessments/[assessmentId]/take/page.tsx"`
- `"frontend/src/app/assessments/course/[courseId]/new/page.tsx"`
- `frontend/src/app/assessments/page.tsx`
- `frontend/src/components/atoms/CountdownTimer/CountdownTimer.tsx`
- `frontend/src/components/atoms/LoadingIndicator/LoadingIndicator.tsx`
- `frontend/src/components/atoms/PassFailBadge/PassFailBadge.tsx`
- `frontend/src/components/atoms/StatusBadge/StatusBadge.tsx`
- `frontend/src/components/molecules/AttemptResultView/AttemptResultView.tsx`
- `frontend/src/components/molecules/EmptyState/EmptyState.tsx`
- `frontend/src/components/molecules/ErrorAlert/ErrorAlert.tsx`
- `frontend/src/components/molecules/NextAttemptAction/NextAttemptAction.tsx`
- `frontend/src/components/molecules/PageHeader/PageHeader.tsx` (new)
- `frontend/src/components/molecules/StatCard/StatCard.tsx` (new)
- `frontend/src/components/molecules/ViewAsToggle/ViewAsToggle.tsx`
- `frontend/src/components/organisms/AssessmentDetail/AssessmentDetail.tsx`
- `frontend/src/components/organisms/AssessmentList/AssessmentList.tsx`
- `frontend/src/components/organisms/AttemptHistory/AttemptHistory.tsx`
- `frontend/src/components/organisms/AttemptsTable/AttemptsTable.tsx`
- `frontend/src/components/organisms/LifecycleActions/LifecycleActions.tsx`
- `frontend/src/components/organisms/QuizBuilderForm/QuizBuilderForm.tsx`
- `frontend/src/components/organisms/SettingsForm/SettingsForm.tsx`
- `frontend/src/components/organisms/TakeQuiz/TakeQuiz.tsx`
- `frontend/src/components/templates/AssessmentPageShell/AssessmentPageShell.tsx` (new)
- `frontend/src/styles/assessment-ui.ts` (new - the M1 colours/classes in one place)

### 4. Task C - backend red

```powershell
git apply --cached .git/m5-queue/04-C-backend-red.patch
git commit -m "M5 test(red): CODING questions backend - test cases (sample/hidden), Java runner limits, run samples, grading by tests passed, V5_3"
```
Files (tests only):
- `backend/src/test/java/com/revature/lms/assessment/AssessmentFixtures.java`
- `backend/src/test/java/com/revature/lms/assessment/application/service/AssessmentServiceTest.java`
- `backend/src/test/java/com/revature/lms/assessment/application/service/AttemptServiceTest.java`
- `backend/src/test/java/com/revature/lms/assessment/application/service/CodingGraderTest.java` (new)
- `backend/src/test/java/com/revature/lms/assessment/application/service/CodingQuestionsTest.java` (new)
- `backend/src/test/java/com/revature/lms/assessment/coding/OutputComparatorTest.java` (new)
- `backend/src/test/java/com/revature/lms/assessment/coding/ProcessJavaCodeRunnerTest.java` (new)
- `backend/src/test/java/com/revature/lms/assessment/config/AssessmentCodingDevConfigTest.java` (new)
- `backend/src/test/java/com/revature/lms/assessment/presentation/AttemptControllerTest.java`
- `backend/src/test/java/com/revature/lms/assessment/presentation/CodingEndpointsTest.java` (new)
- `backend/src/test/java/com/revature/lms/assessment/repository/AssessmentRepositoryTest.java`
- `backend/src/test/java/com/revature/lms/assessment/repository/AssessmentSchemaPostgresTest.java`

Red evidence: this commit does not compile (72 "cannot find symbol" errors - the classes don't exist yet).

### 5. Task C - backend green

```powershell
git apply --cached .git/m5-queue/05-C-backend-green.patch
git commit -m "M5 feat(green): CODING questions backend - V5_3, ProcessJavaCodeRunner (separate JVM, timeout, -Xmx, output cap, empty env, no shell), run samples endpoint, dev-only switch"
```
Files (code + docs only):
- `DOCS/M5-ASSESSMENT-PLAN.md` (new sections 11 CODING questions, 12 Known limitations - "Code runs without a container sandbox")
- `backend/src/main/resources/db/migration/V5_3__coding_questions.sql` (new)
- `backend/src/main/resources/assessment/coding-dev.properties` (new)
- `backend/src/main/java/com/revature/lms/assessment/application/dto/AssessmentResponse.java`
- `backend/src/main/java/com/revature/lms/assessment/application/dto/AttemptResultResponse.java`
- `backend/src/main/java/com/revature/lms/assessment/application/dto/QuestionRequest.java`
- `backend/src/main/java/com/revature/lms/assessment/application/dto/RunCodeRequest.java` (new)
- `backend/src/main/java/com/revature/lms/assessment/application/dto/RunSamplesResponse.java` (new)
- `backend/src/main/java/com/revature/lms/assessment/application/dto/SubmitAttemptRequest.java`
- `backend/src/main/java/com/revature/lms/assessment/application/dto/TestCaseRequest.java` (new)
- `backend/src/main/java/com/revature/lms/assessment/application/mapper/AssessmentMapper.java`
- `backend/src/main/java/com/revature/lms/assessment/application/mapper/AttemptMapper.java`
- `backend/src/main/java/com/revature/lms/assessment/application/service/AssessmentService.java`
- `backend/src/main/java/com/revature/lms/assessment/application/service/AttemptService.java`
- `backend/src/main/java/com/revature/lms/assessment/application/service/CodingGrader.java` (new)
- `backend/src/main/java/com/revature/lms/assessment/application/service/CodingSettings.java` (new)
- `backend/src/main/java/com/revature/lms/assessment/coding/` (new: CaseOutput, CodeRunResult, CodeRunner, CodeRunnerLimits, OutputComparator, ProcessJavaCodeRunner, RunOutcome)
- `backend/src/main/java/com/revature/lms/assessment/config/AssessmentCodingConfig.java` (new)
- `backend/src/main/java/com/revature/lms/assessment/config/AssessmentCodingDevConfig.java` (new)
- `backend/src/main/java/com/revature/lms/assessment/config/AssessmentSecurityConfig.java` (1 line: run endpoint = LEARNER)
- `backend/src/main/java/com/revature/lms/assessment/domain/entity/AttemptAnswer.java`
- `backend/src/main/java/com/revature/lms/assessment/domain/entity/Question.java`
- `backend/src/main/java/com/revature/lms/assessment/domain/entity/QuestionTestCase.java` (new)
- `backend/src/main/java/com/revature/lms/assessment/domain/enums/CodeLanguage.java` (new)
- `backend/src/main/java/com/revature/lms/assessment/domain/enums/QuestionType.java`
- `backend/src/main/java/com/revature/lms/assessment/exception/CodeRunnerBusyException.java` (new)
- `backend/src/main/java/com/revature/lms/assessment/exception/CodingDisabledException.java` (new)
- `backend/src/main/java/com/revature/lms/assessment/presentation/AttemptController.java`

### 6. Task C - frontend red

```powershell
git apply --cached .git/m5-queue/06-C-frontend-red.patch
git commit -m "M5 test(red): CODING questions frontend - builder test cases, code box + Run samples, tests-passed results, mock + service"
```
Files (tests only):
- `frontend/src/tests/assessments/CodingQuestions.test.tsx` (new, 26 tests)
- `frontend/src/tests/assessments/AssessmentViews.test.tsx` (course 2 now has 2 quizzes)
- `frontend/src/tests/assessments/assessments-mock.test.ts` (comment only)

Red evidence: 26 failed, 175 passed.

### 7. Task C - frontend green

```powershell
git apply --cached .git/m5-queue/07-C-frontend-green.patch
git commit -m "M5 feat(green): CODING questions frontend - Coding (Java) in quiz builder, CodeQuestion with Run samples, tests passed on results, mock quiz 202"
```
Files (code only):
- `frontend/src/components/molecules/AttemptResultView/AttemptResultView.tsx`
- `frontend/src/components/molecules/CodeQuestion/CodeQuestion.tsx` (new)
- `frontend/src/components/organisms/QuizBuilderForm/QuizBuilderForm.tsx`
- `frontend/src/components/organisms/TakeQuiz/TakeQuiz.tsx`
- `frontend/src/services/assessment-service.ts`
- `frontend/src/services/mocks/assessments.mock.ts`
- `frontend/src/types/assessment.ts`

### 8. Extra backend tests (tests only, written after the code - see note)

```powershell
git apply --cached .git/m5-queue/08-C-backend-coverage-tests.patch
git commit -m "M5 test: runner edge cases (compile timeout, busy, bad work folder), JWT misconfiguration, 415/401/403 error JSON"
```
Files:
- `backend/src/test/java/com/revature/lms/assessment/coding/ProcessJavaCodeRunnerEdgeCasesTest.java` (new)
- `backend/src/test/java/com/revature/lms/assessment/presentation/ExceptionHandlerEdgeCasesTest.java` (new)
- `backend/src/test/java/com/revature/lms/assessment/security/AssessmentJwtDecodersTest.java` (new)

---

## Needs Bhavik

1. **Postgres schema test** - run `AssessmentSchemaPostgresTest` in your PowerShell (needs POSTGRES_PASSWORD).
   It now also checks V5_3 (code answer round trip, "option OR code" check, CODING needs a language).
2. **Reset lms_dev** - V5_3 is a new migration: drop and recreate `lms_dev` before `spring-boot:run`.
3. **Optional, shared file:** coding is switched on for `dev` from my own `resources/assessment/coding-dev.properties`
   (loaded by `AssessmentCodingDevConfig`, `@Profile("dev")`) so I didn't have to touch `application-dev.yml`.
   If you prefer, move `assessment.coding.enabled: true` into `application-dev.yml` (ask the team) and delete my file + config.
4. **Look at the restyle** in the browser (`npm run dev`, mock mode) - tests can't judge colours/spacing.
5. **Eclipse:** press **F5 (Refresh)** on the `lms` project - many new backend files.

## Things you should know (disclosures)

- **Project-wide JaCoCo gate:** after Task C's code it dropped to 93.5% (< 0.951) because of the runner's error
  paths. Commit 8 adds tests for those (+ the old untested JWT misconfiguration and 415/401/403 branches) and it is
  back to 95.4%. Those tests were written **after** the code, so commit 8 isn't a red/green pair - it's labelled "test:".
- **Found a gap (not fixed):** a wrong HTTP method (e.g. `DELETE /api/v1/attempts/1/submit`) returns **405 with an
  empty body**, not our error JSON - Spring rejects it before choosing a controller, so the controller-scoped
  `AssessmentExceptionHandler.handleMethod` never runs. The test documents this; fixing it is a separate decision.
- **Two existing backend tests changed (in red commit 4):** `AttemptServiceTest` (AnswerResult now has 3 more
  fields: code, testsPassed, testsTotal) and `AttemptControllerTest` (an answer must have an option **or** code -
  error field is now `answers[0].optionOrCode` instead of `answers[0].selectedOptionId`; plus a "both" test).
- **Behaviour change:** option counts are now checked in the service per type, so a choice question with 1 option
  now returns **400 INVALID_QUESTION** ("must have 2 to 6 options") instead of 400 VALIDATION_FAILED.
- **Coding is OFF outside dev:** creating a CODING question -> 400 INVALID_QUESTION "...not enabled on this server";
  run/submit code -> 503 CODING_DISABLED. Runner busy -> 503 CODE_RUNNER_BUSY.
- **Mock mode can't run Java.** Its stand-in: unbalanced `{ }` = compile error; starter code unchanged = all tests
  fail; any other code = all pass. Real grading only happens with the backend (dev profile).
- **Task A:** `useAssessmentResource` now resets its state when the page is hidden (Next 16 keeps left pages alive
  with their state - that is what showed attempt 2's result). TakeQuiz asks the server again on every visit.
- **Task B:** the trainer "Attempts" stat card makes one small request per non-draft quiz (`size=1`) to count;
  it shows "-" if one fails.
- Mock seed: new quiz **202 "Java Coding Practice"** in course 2 (learner 7 can take it). Course 1 is unchanged.
- One harmless `act()` warning from the old "shows loading first" TakeQuiz test (as before).
