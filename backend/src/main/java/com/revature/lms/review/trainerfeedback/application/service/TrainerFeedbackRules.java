package com.revature.lms.review.trainerfeedback.application.service;

/** The numbers behind trainer feedback, in one place. */
public final class TrainerFeedbackRules {

    /** A trainer sees averages and comments only from this many answers on, so no learner can be identified. */
    public static final int MIN_RESPONSES_FOR_RESULTS = 3;

    /** Admin flag "Needs attention": overall average below this, with at least MIN_RESPONSES_FOR_RESULTS answers. */
    public static final double NEEDS_ATTENTION_BELOW = 3.0;

    public static final String THANKS_MESSAGE = "Thanks, your feedback is anonymous to your trainer.";

    private TrainerFeedbackRules() {
    }
}
