# M5 Assessment - Postman collection

Files:
- `M5-Assessment.postman_collection.json` - every `/api/v1` assessment endpoint (16), 42 requests in 6 folders,
  each with tests for the status code (incl. **401 / 403 / 404 / 409**) and the error `code`.
- `M5-Assessment.postman_environment.json` - `baseUrl`, `token`, `jwtSecretBase64`, `issuer`, user/course ids.

Run it top to bottom with the **Collection Runner** (later requests use ids saved by earlier ones:
`assessmentId`, `attemptId`, option ids...).

## 1. Tokens (the M1 login is not merged yet)

The backend checks HS256 tokens in the Identity module's format. Start the backend with a secret and issuer
(environment variables - no shared file is changed). PowerShell, from `backend/`:

```powershell
# once: make a random 32-byte secret and keep it somewhere safe (NOT in the repo)
$bytes = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Fill($bytes); [Convert]::ToBase64String($bytes)

$env:APP_SECURITY_JWT_SECRET = "<that Base64 value>"
$env:APP_SECURITY_JWT_ISSUER = "https://lms.revature.com"
$env:POSTGRES_PASSWORD = "<your password>"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

In Postman, select the **M5 Assessment - local dev** environment and paste the same Base64 value into
`jwtSecretBase64` (a *secret* variable - its value is empty in the file). The collection's pre-request script then
signs a fresh token per role before every request: trainer 5, other trainer 6, learner 7, other learner 8,
not-enrolled learner 9. Once M1's login exists, leave `jwtSecretBase64` empty and paste real tokens instead
(`token` and the `*Token` collection variables).

## 2. Test data in lms_dev

Courses, users and enrolments belong to other modules. Until they have their own data, insert these rows once
(psql: `& "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d lms_dev`):

```sql
INSERT INTO monolith."user" (user_id, email, password_hash, first_name, last_name) VALUES
  (5, 'trainer5@m5.dev', 'x', 'Tina', 'Trainer'), (6, 'trainer6@m5.dev', 'x', 'Tom', 'Trainer'),
  (7, 'learner7@m5.dev', 'x', 'Leo', 'Learner'),  (8, 'learner8@m5.dev', 'x', 'Lea', 'Learner'),
  (9, 'learner9@m5.dev', 'x', 'Nia', 'NotEnrolled')
ON CONFLICT DO NOTHING;
INSERT INTO monolith.course (course_id, trainer_id, name, status) VALUES
  (1, 5, 'Java Fundamentals', 'PUBLISHED'), (2, 6, 'Spring Boot REST APIs', 'PUBLISHED')
ON CONFLICT DO NOTHING;
INSERT INTO monolith.enrollment (user_id, course_id, status) VALUES (7, 1, 'ACTIVE'), (8, 1, 'ACTIVE')
ON CONFLICT DO NOTHING;
-- explicit ids were used, so move the identity sequences past them:
SELECT setval(pg_get_serial_sequence('monolith."user"', 'user_id'), (SELECT max(user_id) FROM monolith."user"));
SELECT setval(pg_get_serial_sequence('monolith.course', 'course_id'), (SELECT max(course_id) FROM monolith.course));
```

## 3. What each folder proves

| Folder | Proves |
|---|---|
| 0. Security (401) | no token / unverifiable token -> 401 `UNAUTHENTICATED` |
| 1. Trainer | 400 validation, create (201 + Location), edit draft, drafts hidden from learners (404), publish, 409 on wrong transitions / editing a published quiz, settings |
| 2. Security (403) | learner can't manage, other course's trainer can't see/manage (`NOT_COURSE_OWNER`), not enrolled (`NOT_ENROLLED`), trainer can't take quizzes |
| 3. Learner | no correct answers in learner JSON, start (201) / resume (200, same attempt), ownership (`NOT_ATTEMPT_OWNER`), submit + score, 409 double submit, 409 `MAX_ATTEMPTS_REACHED`, history |
| 4. Trainer results | paged attempts, close -> 409 for learners, reopen, archive, soft delete (204) -> 404 |
| 5. CODING (dev only) | hidden test cases never sent, run samples, graded on all tests |

The same scenarios are automated in the backend integration tests (`com.revature.lms.assessment.integration`).
