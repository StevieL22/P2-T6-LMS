# M5 – Reviews & Learner Feedback (backend, part 1)

## Files
backend/src/main/resources/db/migration/V2__review_moderation_and_soft_delete.sql
backend/src/main/java/com/revature/lms/review/
  application/dto/       CreateReviewRequest, UpdateReviewRequest, ModerateReviewRequest,
                         ReviewResponse, RatingSummaryResponse
  application/service/   ReviewService (business rules), EnrollmentGateway (what M5 needs from M4)
  domain/entity/         Review
  domain/enums/          ReviewStatus (PENDING, APPROVED, REJECTED)
  exception/             ReviewNotFound (404), EnrollmentNotFound (404), DuplicateReview (409),
                         ReviewNotEligible (403), InvalidModeration (400), InvalidRating (400)
  repository/            ReviewRepository, JdbcEnrollmentGateway (temporary)
backend/src/test/java/com/revature/lms/review/application/service/ReviewServiceTest.java

## Rules implemented
- Only the learner who owns a COMPLETED enrollment (completed_at set) can review it
- One review per enrollment -> 409
- Rating 1-5
- New/edited reviews are PENDING until an ADMIN approves or rejects
- Only APPROVED + active reviews are public and counted in the rating summary
- Delete = soft delete (is_active = false), by the owner or an admin

## Still to do
- ReviewController (/api/v1/reviews) once M1's security (JWT, LmsUserPrincipal) is merged into develop
- Replace JdbcEnrollmentGateway with an adapter over M4's EnrollmentService once it is on develop
- Confirm the migration version number (V2) with the team
