package com.revature.lms.review.repository;

import com.revature.lms.review.domain.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    /** Includes soft-deleted rows: the database allows only one review row per enrolment, ever. */
    boolean existsByEnrollmentId(Long enrollmentId);

    Optional<Review> findByIdAndActiveTrue(Long id);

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
