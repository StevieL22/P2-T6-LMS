package com.revature.lms.review.trainerfeedback.repository;

import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface TrainerFeedbackSubmissionRepository extends JpaRepository<TrainerFeedbackSubmission, Long> {

    boolean existsByRequestIdAndLearnerId(Long requestId, Long learnerId);

    List<TrainerFeedbackSubmission> findByRequestIdInOrderByCreatedAtAscIdAsc(Collection<Long> requestIds);

    /** Which of these requests the learner has already answered. */
    @Query("SELECT s.requestId FROM TrainerFeedbackSubmission s WHERE s.learnerId = :learnerId AND s.requestId IN :requestIds")
    List<Long> findAnsweredRequestIds(@Param("learnerId") Long learnerId, @Param("requestIds") Collection<Long> requestIds);
}
