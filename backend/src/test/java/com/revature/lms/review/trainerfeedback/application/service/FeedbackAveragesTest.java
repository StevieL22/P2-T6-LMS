package com.revature.lms.review.trainerfeedback.application.service;

import com.revature.lms.review.trainerfeedback.application.dto.CategoryAverages;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.revature.lms.review.trainerfeedback.TrainerFeedbackFixtures.answer;
import static org.assertj.core.api.Assertions.assertThat;

class FeedbackAveragesTest {

    @Test
    void averagesEachCategoryToOneDecimalIgnoringUnansweredCategories() {
        CategoryAverages averages = FeedbackAverages.of(List.of(
                answer(1, 300, 7, 5, 4, null, 5, 3, null),
                answer(2, 300, 8, 4, 4, null, null, 4, null),
                answer(3, 300, 9, 4, 5, 2, null, 4, null)));

        assertThat(averages.overall()).isEqualTo(4.3);       // 13 / 3 = 4.33
        assertThat(averages.clarity()).isEqualTo(4.3);
        assertThat(averages.pace()).isEqualTo(2.0);
        assertThat(averages.helpfulness()).isEqualTo(5.0);
        assertThat(averages.engagement()).isEqualTo(3.7);    // 11 / 3 = 3.67
    }

    @Test
    void noAnswersMeansNoAverages() {
        CategoryAverages averages = FeedbackAverages.of(List.of());

        assertThat(averages).isEqualTo(new CategoryAverages(null, null, null, null, null));
        assertThat(FeedbackAverages.rawOverall(List.of())).isNull();
    }

    @Test
    void rawOverallIsNotRoundedSoTrendsCompareExactValues() {
        assertThat(FeedbackAverages.rawOverall(List.of(answer(1, 300, 7, 5), answer(2, 300, 8, 4), answer(3, 300, 9, 4))))
                .isEqualTo(13.0 / 3);
        assertThat(FeedbackAverages.round(4.25)).isEqualTo(4.3);
        assertThat(FeedbackAverages.round(2.649)).isEqualTo(2.6);
    }
}
