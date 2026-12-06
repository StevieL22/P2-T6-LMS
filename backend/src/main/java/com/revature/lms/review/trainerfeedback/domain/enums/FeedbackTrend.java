package com.revature.lms.review.trainerfeedback.domain.enums;

/** Admin insights: overall average of a trainer's latest answered request compared with the one before. */
public enum FeedbackTrend {
    UP,
    DOWN,
    SAME,
    /** fewer than two requests with answers - nothing to compare */
    NONE
}
