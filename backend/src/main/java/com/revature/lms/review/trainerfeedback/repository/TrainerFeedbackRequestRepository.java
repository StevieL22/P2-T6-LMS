package com.revature.lms.review.trainerfeedback.repository;

import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackRequest;
import com.revature.lms.review.trainerfeedback.domain.enums.FeedbackRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface TrainerFeedbackRequestRepository extends JpaRepository<TrainerFeedbackRequest, Long> {

    List<TrainerFeedbackRequest> findByCourseIdAndStatus(Long courseId, FeedbackRequestStatus status);

    List<TrainerFeedbackRequest> findByCourseIdInAndStatus(Collection<Long> courseIds, FeedbackRequestStatus status);

    /** "My teaching feedback": newest first. */
    List<TrainerFeedbackRequest> findByTrainerIdOrderByCreatedAtDescIdDesc(Long trainerId);

    /** Admin insights: every request, newest first. */
    List<TrainerFeedbackRequest> findAllByOrderByCreatedAtDescIdDesc();
}
