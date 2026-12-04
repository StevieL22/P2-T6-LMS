# M3 Delivery and Verification

M3 is implemented on `feature-m3`. The isolated development demo runs the trainer and learner interfaces against the actual M3 APIs and a PostgreSQL database migrated by Flyway. See the [startup guide and API reference](M3-guide.md) and the [presentation walkthrough](M3-presentation.md).

## Test results

| Check | Result |
| --- | --- |
| Backend Maven clean verify | 21 tests passed. The repository-wide JaCoCo gate passed at 96.94% line coverage. |
| M3 backend JaCoCo | 99.74% line coverage, 98.07% instruction coverage, and 84.69% branch coverage. |
| Frontend Jest | 17 tests passed. M3 routes and feature files reached 98.98% line coverage and 91.67% branch coverage. Repository-wide frontend line coverage was 97.06%. |
| Next.js and tooling | ESLint, TypeScript, and Next.js production builds passed. |
| Cypress on the themed application | 2 specs passed, including live trainer creation, reordering, resource attachment, learner progress, and persistence after reload. |
| PostgreSQL 18 | Flyway V1 and Hibernate validation passed against an isolated instance. A direct SQL check confirmed active test module rows, an optional lesson at position 1, a required lesson at position 2, its resource, and a COMPLETED progress row with both timestamps. |
| Browser visual checks | Verified navy background and text contrast, trainer dialog sizing and Escape dismissal, and mobile layout without horizontal overflow. |

The backend coverage figures come from the clean Maven run. Frontend M3 coverage includes the three new feature routes and the files under `src/features/content`. Cypress and the PostgreSQL smoke test are separate from these coverage totals. MongoDB logged a local connection refusal while the application and M3 tests completed.

## Created files

- `DOCS/M3-delivery.md`
- `DOCS/M3-guide.md`
- `DOCS/M3-phase-1.md`
- `DOCS/M3-presentation.md`
- `backend/demo/m3-demo.sql`
- `backend/src/main/java/com/revature/lms/content/controller/ContentController.java`
- `backend/src/main/java/com/revature/lms/content/controller/ContentErrors.java`
- `backend/src/main/java/com/revature/lms/content/demo/DemoContentAccess.java`
- `backend/src/main/java/com/revature/lms/content/demo/DemoContentSecurity.java`
- `backend/src/main/java/com/revature/lms/content/demo/DemoOpenApi.java`
- `backend/src/main/java/com/revature/lms/content/domain/ContentTimestamps.java`
- `backend/src/main/java/com/revature/lms/content/domain/CourseModule.java`
- `backend/src/main/java/com/revature/lms/content/domain/Lesson.java`
- `backend/src/main/java/com/revature/lms/content/domain/LessonProgress.java`
- `backend/src/main/java/com/revature/lms/content/domain/LessonProgressStatus.java`
- `backend/src/main/java/com/revature/lms/content/domain/LessonResource.java`
- `backend/src/main/java/com/revature/lms/content/domain/LessonType.java`
- `backend/src/main/java/com/revature/lms/content/domain/ResourceType.java`
- `backend/src/main/java/com/revature/lms/content/dto/CourseContentResponse.java`
- `backend/src/main/java/com/revature/lms/content/dto/CourseProgressResponse.java`
- `backend/src/main/java/com/revature/lms/content/dto/LessonProgressResponse.java`
- `backend/src/main/java/com/revature/lms/content/dto/LessonRequest.java`
- `backend/src/main/java/com/revature/lms/content/dto/LessonResponse.java`
- `backend/src/main/java/com/revature/lms/content/dto/ModuleRequest.java`
- `backend/src/main/java/com/revature/lms/content/dto/ModuleResponse.java`
- `backend/src/main/java/com/revature/lms/content/dto/ProgressRequest.java`
- `backend/src/main/java/com/revature/lms/content/dto/ReorderRequest.java`
- `backend/src/main/java/com/revature/lms/content/dto/ResourceRequest.java`
- `backend/src/main/java/com/revature/lms/content/dto/ResourceResponse.java`
- `backend/src/main/java/com/revature/lms/content/repository/CourseModuleRepository.java`
- `backend/src/main/java/com/revature/lms/content/repository/LessonProgressRepository.java`
- `backend/src/main/java/com/revature/lms/content/repository/LessonRepository.java`
- `backend/src/main/java/com/revature/lms/content/repository/LessonResourceRepository.java`
- `backend/src/main/java/com/revature/lms/content/service/ContentAccess.java`
- `backend/src/main/java/com/revature/lms/content/service/ContentException.java`
- `backend/src/main/java/com/revature/lms/content/service/ContentPermissions.java`
- `backend/src/main/java/com/revature/lms/content/service/ContentResponses.java`
- `backend/src/main/java/com/revature/lms/content/service/ContentService.java`
- `backend/src/main/java/com/revature/lms/content/service/ProgressService.java`
- `backend/src/test/java/com/revature/lms/content/ContentAccessTests.java`
- `backend/src/test/java/com/revature/lms/content/ContentDtoValidationTests.java`
- `backend/src/test/java/com/revature/lms/content/ContentRepositoryTests.java`
- `backend/src/test/java/com/revature/lms/content/ContentWorkflowTests.java`
- `backend/src/test/java/com/revature/lms/content/controller/ContentErrorsTests.java`
- `backend/src/test/java/com/revature/lms/content/demo/DemoContentAccessTests.java`
- `backend/src/test/java/com/revature/lms/content/demo/DemoContentSecurityTests.java`
- `backend/src/test/java/com/revature/lms/content/service/ContentPermissionsTests.java`
- `frontend/cypress/e2e/m3-content.cy.ts`
- `frontend/src/app/content/page.tsx`
- `frontend/src/app/learn/courses/[courseId]/page.tsx`
- `frontend/src/app/trainer/courses/[courseId]/content/page.tsx`
- `frontend/src/features/content/atoms/ActionButton.tsx`
- `frontend/src/features/content/contentApi.ts`
- `frontend/src/features/content/molecules/Field.tsx`
- `frontend/src/features/content/molecules/LessonBody.tsx`
- `frontend/src/features/content/molecules/OrderControls.tsx`
- `frontend/src/features/content/organisms/ContentWorkspace.tsx`
- `frontend/src/features/content/organisms/LearnerCourse.tsx`
- `frontend/src/features/content/organisms/TrainerEditor.tsx`
- `frontend/src/features/content/templates/ContentShell.tsx`
- `frontend/src/features/content/types.ts`
- `frontend/src/tests/m3-api.test.ts`
- `frontend/src/tests/m3-content.test.tsx`
- `frontend/src/tests/m3-workspace.test.tsx`

## Modified files

- `backend/src/main/resources/application-test.yml`

The test profile initializes the H2 schema used by explicit JPA mappings. V1 and the other profiles retain their existing behavior.
