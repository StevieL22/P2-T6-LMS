// M5 Reviews & Learner Feedback: shapes match the backend DTOs in
// com.revature.lms.review.application.dto (JSON field names are identical).

import type { RoleName } from "@/types/auth";

export type ReviewStatus = "PENDING" | "APPROVED" | "REJECTED";
export type ReviewStatusFilter = ReviewStatus | "ALL";
export type ReviewSort = "newest" | "highest" | "lowest";

/** ReviewResponse: what the author (learner) and admins see. */
export interface Review {
    reviewId: number;
    enrolmentId: number;
    courseId: number;
    courseName: string;
    learnerId: number;
    reviewerName: string;
    rating: number;
    comment: string;
    status: ReviewStatus;
    rejectionReason: string | null;
    createdAt: string;
    updatedAt: string;
    moderatedAt: string | null;
}

/** PublicReviewResponse: approved review on the course page (no ids of the learner). */
export interface PublicReview {
    reviewId: number;
    rating: number;
    comment: string;
    reviewerName: string;
    createdAt: string;
    updatedAt: string;
}

/** EligibleEnrolmentResponse (GET /api/v1/reviews/eligible): one of my enrolments for the learner home. */
export interface EligibleEnrolment {
    enrolmentId: number;
    courseId: number;
    courseName: string;
    trainerName: string;
    /** M4's status: COMPLETED or ACTIVE (cancelled ones are not sent). */
    enrolmentStatus: string;
    completedAt: string | null;
    /** COMPLETED and not reviewed yet */
    canReview: boolean;
    reviewId: number | null;
    reviewStatus: ReviewStatus | null;
}

/** ReviewRequest (create and edit). */
export interface ReviewRequest {
    rating: number;
    comment: string;
}

export interface RejectReviewRequest {
    reason: string;
}

/** RatingSummaryResponse; ratingCounts keys are "5" .. "1". */
export interface RatingSummary {
    courseId: number;
    courseName: string;
    averageRating: number;
    reviewCount: number;
    ratingCounts: Record<string, number>;
}

export interface ModerationStats {
    pending: number;
    approved: number;
    rejected: number;
    total: number;
}

export interface CourseFeedback {
    summary: RatingSummary;
    reviews: ReviewPage<PublicReview>;
}

/** PageResponse<T> from the backend. */
export interface ReviewPage<T> {
    content: T[];
    page: number;
    size: number;
    totalElements: number;
    totalPages: number;
}

/** Who is using the review screens (from the JWT user, or the dev View-as toggle in mock mode). */
export interface ReviewViewer {
    userId: number;
    role: RoleName;
    name: string;
}

/** Same rules as the backend (ReviewRules / ReviewRequest / RejectReviewRequest). */
export const MIN_RATING = 1;
export const MAX_RATING = 5;
export const MIN_COMMENT_LENGTH = 10;
export const MAX_COMMENT_LENGTH = 1000;
export const MIN_REASON_LENGTH = 5;
export const MAX_REASON_LENGTH = 500;
export const MAX_PAGE_SIZE = 50;
