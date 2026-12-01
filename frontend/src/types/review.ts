// M5 Reviews & Learner Feedback: shapes match the backend DTOs in
// com.revature.lms.review.application.dto

export type ReviewStatus = "PENDING" | "APPROVED" | "REJECTED";

export type ModerationDecision = Exclude<ReviewStatus, "PENDING">;

export interface Review {
    reviewId: number;
    enrollmentId: number;
    rating: number;
    comment: string | null;
    status: ReviewStatus;
    createdAt: string;
    updatedAt: string;
}

export interface CreateReviewRequest {
    enrollmentId: number;
    rating: number;
    comment?: string;
}

export interface UpdateReviewRequest {
    rating: number;
    comment?: string;
}

export interface ModerateReviewRequest {
    decision: ModerationDecision;
}

export interface RatingSummary {
    courseId: number;
    averageRating: number;
    reviewCount: number;
}

/** Spring Data Page<T> as serialized by the backend */
export interface ReviewPage {
    content: Review[];
    totalElements: number;
    totalPages: number;
    number: number;
    size: number;
}

export const MIN_RATING = 1;
export const MAX_RATING = 5;
export const MAX_COMMENT_LENGTH = 2000;
