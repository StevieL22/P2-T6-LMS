package com.revature.lms.review.trainerfeedback.application;

import com.revature.lms.review.trainerfeedback.application.dto.CategoryAverages;
import com.revature.lms.review.trainerfeedback.application.dto.FeedbackThanksResponse;
import com.revature.lms.review.trainerfeedback.application.dto.LearnerFeedbackRequestResponse;
import com.revature.lms.review.trainerfeedback.application.dto.TeachingFeedbackResponse;
import com.revature.lms.review.trainerfeedback.application.dto.TrainerFeedbackCourseResponse;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Anonymity by design: the DTOs that trainers and learners receive have NO field that could carry a learner's
 * id, name or e-mail. If someone adds one later, this test fails. (Admin DTOs are allowed to have them.)
 */
class TrainerFeedbackPrivacyTest {

    @ParameterizedTest
    @ValueSource(classes = {TeachingFeedbackResponse.class, CategoryAverages.class, TrainerFeedbackCourseResponse.class,
            LearnerFeedbackRequestResponse.class, FeedbackThanksResponse.class})
    void trainerAndLearnerDtosCarryNoLearnerIdentity(Class<?> dto) {
        assertThat(dto.isRecord()).isTrue();
        String[] fields = Arrays.stream(dto.getRecordComponents()).map(RecordComponent::getName).toArray(String[]::new);

        assertThat(fields).noneMatch(f -> f.toLowerCase().contains("learner"))
                .noneMatch(f -> f.toLowerCase().contains("user"))
                .noneMatch(f -> f.toLowerCase().contains("email"))
                .noneMatch(f -> f.toLowerCase().contains("author"));
    }
}
