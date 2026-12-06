// M5 private Trainer Feedback: shapes match com.revature.lms.review.trainerfeedback.application.dto.
// Trainer and learner shapes never carry a learner's id, name or e-mail; only the admin ones do.

export type FeedbackRequestStatus = "OPEN" | "CLOSED";
export type FeedbackTrend = "UP" | "DOWN" | "SAME" | "NONE";
export type FeedbackCategory = "overall" | "clarity" | "pace" | "helpfulness" | "engagement";

export type CategoryAverages = Record<FeedbackCategory, number | null>;

export interface TrainerFeedbackCourse {
    courseId: number;
    courseName: string;
    openRequestId: number | null;
    openRequestClosesAt: string | null;
}

/** TeachingFeedbackResponse: averages/comments only when responseCount >= minimumResponses. */
export interface TeachingFeedback {
    requestId: number;
    courseId: number;
    courseName: string;
    status: FeedbackRequestStatus;
    message: string | null;
    opensAt: string;
    closesAt: string | null;
    closedAt: string | null;
    responseCount: number;
    minimumResponses: number;
    resultsAvailable: boolean;
    averages: CategoryAverages | null;
    comments: string[];
}

export interface LearnerFeedbackRequest {
    requestId: number;
    courseId: number;
    courseName: string;
    trainerName: string;
    message: string | null;
    closesAt: string | null;
    answered: boolean;
}

export interface FeedbackThanks {
    requestId: number;
    courseName: string;
    message: string;
}

export interface TrainerInsight {
    trainerId: number;
    trainerName: string;
    courseCount: number;
    requestCount: number;
    responseCount: number;
    averages: CategoryAverages;
    lastRequestAt: string | null;
    trend: FeedbackTrend;
    trendDelta: number | null;
    needsAttention: boolean;
}

export interface AdminFeedbackAnswer {
    responseId: number;
    learnerId: number;
    learnerName: string;
    learnerEmail: string | null;
    overall: number;
    clarity: number | null;
    pace: number | null;
    helpfulness: number | null;
    engagement: number | null;
    comment: string | null;
    createdAt: string;
}

export interface AdminFeedbackRequest {
    requestId: number;
    courseId: number;
    courseName: string;
    status: FeedbackRequestStatus;
    message: string | null;
    opensAt: string;
    closesAt: string | null;
    closedAt: string | null;
    createdAt: string;
    responseCount: number;
    averages: CategoryAverages;
    responses: AdminFeedbackAnswer[];
}

export interface TrainerInsightDetail {
    trainer: TrainerInsight;
    requests: AdminFeedbackRequest[];
}

export interface FeedbackRequestCreate {
    courseId: number;
    message?: string | null;
    closesAt?: string | null;
}

export interface FeedbackSubmission {
    overall: number;
    clarity: number | null;
    pace: number | null;
    helpfulness: number | null;
    engagement: number | null;
    comment: string | null;
}

export interface InsightFilters {
    courseId?: number | null;
    from?: string | null;
    to?: string | null;
    flaggedOnly?: boolean;
}

/** The four optional categories, in the order the form and the bars show them. */
export const FEEDBACK_CATEGORIES: { key: Exclude<FeedbackCategory, "overall">; label: string }[] = [
    { key: "clarity", label: "Clarity" },
    { key: "pace", label: "Pace" },
    { key: "helpfulness", label: "Helpfulness" },
    { key: "engagement", label: "Engagement" },
];

/** Same rules as the backend (TrainerFeedbackRules, DTO annotations). */
export const MIN_RESPONSES_FOR_RESULTS = 3;
export const NEEDS_ATTENTION_BELOW = 3;
export const MAX_FEEDBACK_COMMENT_LENGTH = 1000;
export const MAX_REQUEST_MESSAGE_LENGTH = 500;
export const FEEDBACK_THANKS = "Thanks, your feedback is anonymous to your trainer.";
