package com.revature.lms.review.application.service;

import com.revature.lms.review.application.dto.CourseFeedbackResponse;
import com.revature.lms.review.application.dto.PageResponse;
import com.revature.lms.review.application.dto.PublicReviewResponse;
import com.revature.lms.review.application.dto.RatingSummaryResponse;
import com.revature.lms.review.application.service.CourseGateway.CourseInfo;
import com.revature.lms.review.exception.CourseNotFoundException;
import com.revature.lms.review.exception.ReviewAccessDeniedException;
import com.revature.lms.review.exception.ReviewException;
import com.revature.lms.review.repository.ReviewRepository;
import com.revature.lms.review.repository.ReviewRepository.RatingCount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.revature.lms.review.ReviewFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrainerFeedbackServiceTest {

    @Mock
    private CourseGateway courses;
    @Mock
    private ReviewRepository reviews;
    @Mock
    private ReviewService reviewService;

    private TrainerFeedbackService service;

    private static final CourseInfo SPRING = new CourseInfo(2L, TRAINER_ID, "Spring Boot APIs", true);

    @BeforeEach
    void setUp() {
        service = new TrainerFeedbackService(courses, reviews, reviewService);
    }

    private static RatingCount row(long courseId, long rating, long total) {
        RatingCount r = mock(RatingCount.class);
        when(r.getCourseId()).thenReturn(courseId);
        when(r.getRating()).thenReturn(rating);
        when(r.getTotal()).thenReturn(total);
        return r;
    }

    @Test
    void trainerSeesASummaryForEachOwnCourse() {
        when(courses.findActiveByTrainer(TRAINER_ID)).thenReturn(List.of(COURSE, SPRING));
        List<RatingCount> rows = List.of(row(COURSE_ID, 5, 1), row(COURSE_ID, 3, 1));
        when(reviews.countApprovedRatings(List.of(COURSE_ID, 2L))).thenReturn(rows);

        List<RatingSummaryResponse> list = service.getMyCourses(TRAINER);

        assertThat(list).extracting(RatingSummaryResponse::courseName).containsExactly("Java Fundamentals", "Spring Boot APIs");
        assertThat(list.get(0).averageRating()).isEqualTo(4.0);
        assertThat(list.get(0).reviewCount()).isEqualTo(2);
        assertThat(list.get(1).reviewCount()).isZero();
    }

    @Test
    void trainerWithoutCoursesGetsAnEmptyList() {
        when(courses.findActiveByTrainer(TRAINER_ID)).thenReturn(List.of());

        assertThat(service.getMyCourses(TRAINER)).isEmpty();
        verifyNoInteractions(reviews);
    }

    @Test
    void adminSeesEveryActiveCourse() {
        when(courses.findAllActive()).thenReturn(List.of(COURSE));
        when(reviews.countApprovedRatings(List.of(COURSE_ID))).thenReturn(List.of());

        assertThat(service.getMyCourses(ADMIN)).hasSize(1);
        verify(courses).findAllActive();
    }

    @Test
    void learnersCannotUseTheTrainerView() {
        Throwable thrown = catchThrowable(() -> service.getMyCourses(LEARNER));

        assertThat(thrown).isInstanceOf(ReviewAccessDeniedException.class);
        assertThat(((ReviewException) thrown).getCode()).isEqualTo("ROLE_NOT_ALLOWED");
        assertThatThrownBy(() -> service.getCourseFeedback(LEARNER, COURSE_ID, null, 0, 10))
                .isInstanceOf(ReviewAccessDeniedException.class);
    }

    @Test
    void trainerGetsSummaryAndReviewsForOwnCourse() {
        RatingSummaryResponse summary = new RatingSummaryResponse(COURSE_ID, "Java Fundamentals", 4.5, 2,
                Map.of(5, 1L, 4, 1L, 3, 0L, 2, 0L, 1, 0L));
        PageResponse<PublicReviewResponse> page = new PageResponse<>(List.of(), 0, 10, 0, 0);
        when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));
        when(reviewService.getRatingSummary(COURSE_ID)).thenReturn(summary);
        when(reviewService.getCourseReviews(COURSE_ID, "highest", 0, 10)).thenReturn(page);

        CourseFeedbackResponse feedback = service.getCourseFeedback(TRAINER, COURSE_ID, "highest", 0, 10);

        assertThat(feedback.summary()).isSameAs(summary);
        assertThat(feedback.reviews()).isSameAs(page);
    }

    @Test
    void otherTrainersCourseIs403() {
        when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));

        Throwable thrown = catchThrowable(() -> service.getCourseFeedback(OTHER_TRAINER, COURSE_ID, null, 0, 10));

        assertThat(thrown).isInstanceOf(ReviewAccessDeniedException.class);
        assertThat(((ReviewException) thrown).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(((ReviewException) thrown).getCode()).isEqualTo("NOT_COURSE_TRAINER");
        verifyNoInteractions(reviewService);
    }

    @Test
    void adminCanOpenAnyCourseAndUnknownCourseIs404() {
        when(courses.findById(COURSE_ID)).thenReturn(Optional.of(COURSE));
        when(courses.findById(99L)).thenReturn(Optional.empty());

        service.getCourseFeedback(ADMIN, COURSE_ID, null, 0, 10);

        verify(reviewService).getRatingSummary(COURSE_ID);
        assertThatThrownBy(() -> service.getCourseFeedback(TRAINER, 99L, null, 0, 10))
                .isInstanceOf(CourseNotFoundException.class);
    }
}
