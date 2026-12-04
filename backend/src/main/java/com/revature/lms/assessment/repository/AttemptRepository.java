package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.domain.entity.Attempt;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.revature.lms.assessment.domain.enums.AttemptStatus;

import java.util.List;
import java.util.Optional;

/** Database access for graded attempts. Attempts are never deleted. */
public interface AttemptRepository extends JpaRepository<Attempt, Long> {

    /** The learner's attempt in one status - used to find their open (IN_PROGRESS) attempt. */
    Optional<Attempt> findByAssessmentIdAndUserIdAndStatus(Long assessmentId, Long userId, AttemptStatus status);

    /** How many times this learner has tried this quiz (any status) - used to enforce max attempts. */
    long countByAssessmentIdAndUserId(Long assessmentId, Long userId);

    /** A learner's own history for one quiz: attempt 1, 2, 3... */
    List<Attempt> findByAssessmentIdAndUserIdOrderByAttemptNumberAsc(Long assessmentId, Long userId);

    /** Every learner's attempts for one quiz, newest first, one page at a time (trainer view). */
    Page<Attempt> findByAssessmentIdOrderBySubmittedAtDesc(Long assessmentId, Pageable pageable);
}
