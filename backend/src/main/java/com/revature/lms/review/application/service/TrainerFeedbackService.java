package com.revature.lms.review.application.service;

import com.revature.lms.review.application.dto.CourseFeedbackResponse;
import com.revature.lms.review.application.dto.RatingSummaryResponse;
import com.revature.lms.review.application.service.CourseGateway.CourseInfo;
import com.revature.lms.review.exception.CourseNotFoundException;
import com.revature.lms.review.exception.ReviewAccessDeniedException;
import com.revature.lms.review.repository.ReviewRepository;
import com.revature.lms.review.repository.ReviewRepository.RatingCount;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Trainer feedback (FR-M5-11): a trainer sees the rating summary and approved reviews of THEIR OWN
 * courses only (another trainer's course is 403 NOT_COURSE_TRAINER). Admins may open any course.
 */
@Service
@Transactional(readOnly = true)
public class TrainerFeedbackService {

    private final CourseGateway courses;
    private final ReviewRepository reviews;
    private final ReviewService reviewService;

    public TrainerFeedbackService(CourseGateway courses, ReviewRepository reviews, ReviewService reviewService) {
        this.courses = courses;
        this.reviews = reviews;
        this.reviewService = reviewService;
    }

    /** One summary per course: the trainer's own active courses, or every active course for an admin. */
    public List<RatingSummaryResponse> getMyCourses(ReviewActor actor) {
        requireTrainerOrAdmin(actor);
        List<CourseInfo> list = actor.isAdmin() ? courses.findAllActive() : courses.findActiveByTrainer(actor.userId());
        if (list.isEmpty()) {
            return List.of();
        }
        List<RatingCount> rows = reviews.countApprovedRatings(list.stream().map(CourseInfo::courseId).toList());
        return list.stream()
                .map(c -> RatingSummaryCalculator.summarize(c.courseId(), c.name(), rows))
                .toList();
    }

    public CourseFeedbackResponse getCourseFeedback(ReviewActor actor, Long courseId, String sort, int page, int size) {
        requireTrainerOrAdmin(actor);
        CourseInfo course = courses.findById(courseId).orElseThrow(() -> new CourseNotFoundException(courseId));
        if (actor.isTrainer() && !course.trainerId().equals(actor.userId())) {
            throw new ReviewAccessDeniedException("NOT_COURSE_TRAINER", "You can only see feedback for your own courses");
        }
        return new CourseFeedbackResponse(
                reviewService.getRatingSummary(courseId),
                reviewService.getCourseReviews(courseId, sort, page, size));
    }

    private static void requireTrainerOrAdmin(ReviewActor actor) {
        if (!actor.isTrainer() && !actor.isAdmin()) {
            throw new ReviewAccessDeniedException("ROLE_NOT_ALLOWED", "Only trainers and admins can see course feedback");
        }
    }
}
