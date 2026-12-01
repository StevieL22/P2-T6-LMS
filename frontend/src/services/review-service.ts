import axios from "axios";

import api from "@/services/api";
import {
    MockApiError,
    mockApprovedReviews,
    mockCreateReview,
    mockRatingSummary,
} from "@/services/mocks/reviews.mock";
import type { CreateReviewRequest, RatingSummary, Review, ReviewPage } from "@/types/review";

// M5 API calls. With NEXT_PUBLIC_USE_MOCKS=true the in-memory mock is used
// instead, so the screens work before the backend endpoints are merged.
const BASE = "/api/v1/reviews";

export function isMockMode(): boolean {
    return process.env.NEXT_PUBLIC_USE_MOCKS === "true";
}

/** requesterId is only used by the mock; the real API reads the user from the JWT. */
export async function createReview(request: CreateReviewRequest, requesterId: number): Promise<Review> {
    if (isMockMode()) {
        return mockCreateReview(requesterId, request);
    }
    const response = await api.post<Review>(BASE, request);
    return response.data;
}

export async function getCourseReviews(courseId: number, page = 0, size = 5): Promise<ReviewPage> {
    if (isMockMode()) {
        return mockApprovedReviews(courseId, page, size);
    }
    const response = await api.get<ReviewPage>(BASE, { params: { courseId, page, size } });
    return response.data;
}

export async function getRatingSummary(courseId: number): Promise<RatingSummary> {
    if (isMockMode()) {
        return mockRatingSummary(courseId);
    }
    const response = await api.get<RatingSummary>(`${BASE}/summary`, { params: { courseId } });
    return response.data;
}

const STATUS_MESSAGES: Record<number, string> = {
    400: "Please check your rating and comment.",
    401: "Please sign in to leave a review.",
    403: "You can review a course only after completing it.",
    404: "We couldn't find that course enrolment.",
    409: "You have already reviewed this course.",
};

/** Turns API, mock or network errors into a message a learner can read. */
export function getReviewErrorMessage(error: unknown): string {
    const fallback = "Something went wrong. Please try again.";

    if (error instanceof MockApiError) {
        return error.message || STATUS_MESSAGES[error.status] || fallback;
    }
    if (axios.isAxiosError<{ message?: string }>(error)) {
        const status = error.response?.status;
        if (!error.response) {
            return "Unable to connect to the server. Please try again later.";
        }
        return error.response.data?.message || (status && STATUS_MESSAGES[status]) || fallback;
    }
    return fallback;
}
