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
}
