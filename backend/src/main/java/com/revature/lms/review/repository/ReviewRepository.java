package com.revature.lms.review.repository;

import com.revature.lms.review.domain.entity.Review;
import com.revature.lms.review.domain.enums.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    /** Includes soft-deleted rows: the database allows only one review row per enrolment, ever. */
    boolean existsByEnrollmentId(Long enrollmentId);

    /** Includes soft-deleted rows, so a learner who deleted a review can write it again (same row). */
    Optional<Review> findByEnrollmentId(Long enrollmentId);

    Optional<Review> findByIdAndActiveTrue(Long id);

    /** "My reviews": every active review of one learner, newest first. */
    List<Review> findByUserIdAndActiveTrueOrderByCreatedAtDesc(Long userId);

    /** Course review list: callers pass status APPROVED and a Sort (newest / highest / lowest). */
    Page<Review> findByCourseIdAndStatusAndActiveTrue(Long courseId, ReviewStatus status, Pageable pageable);

    /** Moderation queue filtered by one status. */
    Page<Review> findByStatusAndActiveTrue(ReviewStatus status, Pageable pageable);

    /** Moderation queue with every status. */
    Page<Review> findByActiveTrue(Pageable pageable);

    /** Admin stat cards: number of active reviews per status (statuses with 0 reviews are missing). */
    @Query("SELECT r.status AS status, COUNT(r) AS total FROM Review r WHERE r.active = true GROUP BY r.status")
    List<StatusCount> countActiveByStatus();

    /** Star breakdown of approved, active reviews for one or more courses: one row per (course, stars). */
    @Query("SELECT r.courseId AS courseId, r.rating AS rating, COUNT(r) AS total FROM Review r "
            + "WHERE r.courseId IN :courseIds "
            + "AND r.status = com.revature.lms.review.domain.enums.ReviewStatus.APPROVED "
            + "AND r.active = true GROUP BY r.courseId, r.rating")
    List<RatingCount> countApprovedRatings(@Param("courseIds") Collection<Long> courseIds);

    interface StatusCount {
        ReviewStatus getStatus();

        Long getTotal();
    }

    interface RatingCount {
        Long getCourseId();

        Long getRating();

        Long getTotal();
    }

    // ---- Used by the current ReviewService; replaced in the service step ----

    /** Approved, active reviews for one course (review -> enrollment -> course). */
    @Query(value = """
            SELECT r.* FROM monolith.review r
            JOIN monolith.enrollment e ON e.enrollment_id = r.enrollment_id
            WHERE e.course_id = :courseId AND r.status = 'APPROVED' AND r.is_active = true
            ORDER BY r.created_at DESC
            """,
            countQuery = """
            SELECT count(*) FROM monolith.review r
            JOIN monolith.enrollment e ON e.enrollment_id = r.enrollment_id
            WHERE e.course_id = :courseId AND r.status = 'APPROVED' AND r.is_active = true
            """,
            nativeQuery = true)
    Page<Review> findApprovedByCourseId(@Param("courseId") Long courseId, Pageable pageable);

    /** Reviews waiting for an admin decision, oldest first. */
    @Query("SELECT r FROM Review r WHERE r.status = com.revature.lms.review.domain.enums.ReviewStatus.PENDING "
            + "AND r.active = true ORDER BY r.createdAt ASC")
    Page<Review> findPendingForModeration(Pageable pageable);

    /** Average rating and count of approved, active reviews for a course. */
    @Query(value = """
            SELECT COALESCE(AVG(r.rating), 0) AS averageRating, COUNT(r.review_id) AS reviewCount
            FROM monolith.review r
            JOIN monolith.enrollment e ON e.enrollment_id = r.enrollment_id
            WHERE e.course_id = :courseId AND r.status = 'APPROVED' AND r.is_active = true
            """,
            nativeQuery = true)
    RatingSummaryView summarizeByCourseId(@Param("courseId") Long courseId);

    interface RatingSummaryView {
        Double getAverageRating();

        Long getReviewCount();
    }
}
