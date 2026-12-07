package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.domain.Attempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {

    long countByAssessmentIdAndUserId(Long assessmentId, Long userId);

    Optional<Attempt> findTopByAssessmentIdAndUserIdOrderByAttemptNumberDesc(Long assessmentId, Long userId);

    List<Attempt> findByAssessmentIdAndUserIdOrderBySubmittedAtDescIdDesc(Long assessmentId, Long userId);

    List<Attempt> findByAssessmentIdOrderBySubmittedAtDescIdDesc(Long assessmentId);
}
