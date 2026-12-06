package com.revature.lms.review.trainerfeedback.application.service;

import com.revature.lms.review.trainerfeedback.application.dto.CategoryAverages;
import com.revature.lms.review.trainerfeedback.domain.entity.TrainerFeedbackSubmission;

import java.util.Collection;
import java.util.Objects;
import java.util.function.Function;

/** Averages per category; unanswered (null) categories are ignored. */
public final class FeedbackAverages {

    public static CategoryAverages of(Collection<TrainerFeedbackSubmission> answers) {
        return new CategoryAverages(
                rounded(answers, TrainerFeedbackSubmission::getOverallRating),
                rounded(answers, TrainerFeedbackSubmission::getClarityRating),
                rounded(answers, TrainerFeedbackSubmission::getPaceRating),
                rounded(answers, TrainerFeedbackSubmission::getHelpfulnessRating),
                rounded(answers, TrainerFeedbackSubmission::getEngagementRating));
    }

    /** Unrounded overall average (for trends), or null without answers. */
    public static Double rawOverall(Collection<TrainerFeedbackSubmission> answers) {
        return average(answers, TrainerFeedbackSubmission::getOverallRating);
    }

    public static double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private static Double rounded(Collection<TrainerFeedbackSubmission> answers, Function<TrainerFeedbackSubmission, Integer> rating) {
        Double average = average(answers, rating);
        return average == null ? null : round(average);
    }

    private static Double average(Collection<TrainerFeedbackSubmission> answers, Function<TrainerFeedbackSubmission, Integer> rating) {
        var stats = answers.stream().map(rating).filter(Objects::nonNull).mapToInt(Integer::intValue).summaryStatistics();
        return stats.getCount() == 0 ? null : stats.getAverage();
    }

    private FeedbackAverages() {
    }
}
