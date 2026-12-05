# Learning Content and Delivery Presentation

## Five minute live demonstration

1. Sign in through M1 as a trainer and open Manage Content for the course you prepared. Point out the ordered module, required lesson, and optional lesson.
2. Add a module called **Practice**. Add a text lesson and an optional lesson. Move the optional lesson above the required one. Add a resource URL to the required lesson.
3. Sign out and sign in through M1 as the enrolled learner. Open the learner workspace for the same course ID. Show that the curriculum order matches and the resource opens. Start the required lesson, mark it complete, then reopen the page to show persisted progress.
4. Open a course ID that does not exist or try the editor with the learner credentials in Swagger. Show that server-side access stops the request. Return to the working course.
5. Show the progress row with the query below or open Swagger to show the documented request and response. Explain how M3 computes required-content completion and hands off overall enrollment completion to M4.

```sql
SELECT l.title, lp.status, lp.started_at, lp.completed_at
FROM monolith.lesson_progress lp
JOIN monolith.lesson l ON l.lesson_id = lp.lesson_id
JOIN monolith.enrollment e ON e.enrollment_id = lp.enrollment_id
JOIN monolith."user" u ON u.user_id = e.user_id
WHERE u.email = '<learner-email>'
ORDER BY lp.progress_id;
```

If time is short, use the existing lessons and skip creating the second module. Rehearse from the [startup and troubleshooting guide](M3-guide.md).

## Talking points

- **My scope:** I implemented curriculum editing, learning delivery, supplementary resource links, and lesson progress in the existing Spring Boot and Next.js monolith.
- **One request:** The learner screen calls Axios. Spring Security authenticates the user. The controller validates the request. The service checks eligibility. JPA reads or writes PostgreSQL, and DTOs return the result.
- **Database design:** Course modules and lessons have positions scoped to their parent. Progress is unique per enrollment and lesson. PostgreSQL creates IDs and audit timestamps.
- **Ordering:** A swap touches several rows. A transaction uses temporary unused positions, flushes, then assigns the final positions. This keeps the unique constraint valid throughout the change.
- **Access:** Trainers manage courses they own. Learners must be enrolled in a published course. The walkthrough uses M1 JWT authentication. My Learning still needs the M4 enrollment-list API.
- **Completion:** Required lessons affect the content completion count. Optional lessons are still tracked. M4 determines whether assessment and enrollment requirements are satisfied.
- **Evidence:** Use the actual test results and coverage figures reported with the handoff. Distinguish the H2 test suite from the PostgreSQL browser workflow.

## Potential technical interview questions

| Question | Suggested answer |
| --- | --- |
| Why use DTOs? | They define the public JSON contract and validate incoming fields. The JPA model can evolve without exposing database columns to clients. |
| Why use scalar IDs for course and enrollment? | The other modules own those entities. Scalar IDs keep M3 independently compilable while PostgreSQL applies the existing foreign keys. |
| How does a lesson stay completed after retries? | The update resolves the same enrollment and lesson row. Completing an already-completed lesson preserves both timestamps, and starting it again leaves it completed. |
| Why use a transaction and a row lock? | The transaction commits related writes together. The lock serializes competing changes to the same rows, and database constraints protect uniqueness. |
| Why test on both H2 and PostgreSQL? | H2 makes API and repository tests fast. PostgreSQL exercises the actual Flyway schema, its trigger, identity columns, and deferrable uniqueness. |
| What happens after deactivating a lesson? | The row and its progress remain. Learner queries exclude inactive lessons. Its original position is still occupied. |
| What stops a learner from modifying someone else's progress? | The service resolves the enrollment from the authenticated identity. The client sends a lesson and a requested status, and no enrollment ID. |
| Where would you improve performance? | Examine the curriculum query count for a large course. If needed, load lessons and resources in batches and group those results before building the response. |
| What integration work remains? | My Learning needs M4’s enrollment-list endpoint. The content API already checks existing enrollments. |
