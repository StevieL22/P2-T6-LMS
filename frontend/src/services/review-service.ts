import axios from "axios";

import api from "@/services/api";
import * as mock from "@/services/mocks/reviews.mock";
import type {
    CourseFeedback,
    EligibleEnrolment,
    ModerationStats,
    PublicReview,
    RatingSummary,
    Review,
    ReviewPage,
    ReviewRequest,
    ReviewSort,
    ReviewStatusFilter,
} from "@/types/review";

// Every M5 call goes through here. Real mode uses the shared axios client (@/services/api adds the
// Bearer token); with NEXT_PUBLIC_USE_MOCKS=true the in-memory mock (same rules + error codes) is used.

const V1 = "/api/v1";

export function isMockMode(): boolean {
    return process.env.NEXT_PUBLIC_USE_MOCKS === "true";
}

/** Runs the mock like a network call: async, and errors become rejected promises. */
async function viaMock<T>(call: () => T): Promise<T> {
    return call();
}

// ---------- learner ----------

export async function createReview(enrolmentId: number, request: ReviewRequest): Promise<Review> {
    if (isMockMode()) return viaMock(() => mock.mockCreateReview(enrolmentId, request));
    const response = await api.post<Review>(`${V1}/enrolments/${enrolmentId}/reviews`, request);
    return response.data;
}

export async function updateReview(reviewId: number, request: ReviewRequest): Promise<Review> {
    if (isMockMode()) return viaMock(() => mock.mockUpdateReview(reviewId, request));
    const response = await api.put<Review>(`${V1}/reviews/${reviewId}`, request);
    return response.data;
}

export async function deleteReview(reviewId: number): Promise<void> {
    if (isMockMode()) return viaMock(() => mock.mockDeleteReview(reviewId));
    await api.delete(`${V1}/reviews/${reviewId}`);
}

export async function getMyReviews(): Promise<Review[]> {
    if (isMockMode()) return viaMock(() => mock.mockMyReviews());
    const response = await api.get<Review[]>(`${V1}/reviews/me`);
    return response.data;
}

/** One call for the learner home: my enrolments with course, trainer and whether each can be reviewed. */
export async function getEligibleEnrolments(): Promise<EligibleEnrolment[]> {
    if (isMockMode()) return viaMock(() => mock.mockEligibleEnrolments());
    const response = await api.get<EligibleEnrolment[]>(`${V1}/reviews/eligible`);
    return response.data;
}

// ---------- public ----------

export async function getCourseReviews(
    courseId: number, sort: ReviewSort = "newest", page = 0, size = 10,
): Promise<ReviewPage<PublicReview>> {
    if (isMockMode()) return viaMock(() => mock.mockCourseReviews(courseId, sort, page, size));
    const response = await api.get<ReviewPage<PublicReview>>(`${V1}/courses/${courseId}/reviews`, {
        params: { sort, page, size },
    });
    return response.data;
}

export async function getRatingSummary(courseId: number): Promise<RatingSummary> {
    if (isMockMode()) return viaMock(() => mock.mockRatingSummary(courseId));
    const response = await api.get<RatingSummary>(`${V1}/courses/${courseId}/rating-summary`);
    return response.data;
}

// ---------- admin ----------

export async function getModerationQueue(
    status: ReviewStatusFilter = "PENDING", page = 0, size = 20,
): Promise<ReviewPage<Review>> {
    if (isMockMode()) return viaMock(() => mock.mockModerationQueue(status, page, size));
    const response = await api.get<ReviewPage<Review>>(`${V1}/reviews/moderation`, { params: { status, page, size } });
    return response.data;
}

export async function getModerationStats(): Promise<ModerationStats> {
    if (isMockMode()) return viaMock(() => mock.mockModerationStats());
    const response = await api.get<ModerationStats>(`${V1}/reviews/moderation/stats`);
    return response.data;
}

export async function approveReview(reviewId: number): Promise<Review> {
    if (isMockMode()) return viaMock(() => mock.mockApproveReview(reviewId));
    const response = await api.patch<Review>(`${V1}/reviews/${reviewId}/approve`);
    return response.data;
}

export async function rejectReview(reviewId: number, reason: string): Promise<Review> {
    if (isMockMode()) return viaMock(() => mock.mockRejectReview(reviewId, reason));
    const response = await api.patch<Review>(`${V1}/reviews/${reviewId}/reject`, { reason });
    return response.data;
}

// ---------- trainer ----------

export async function getTrainerCourses(): Promise<RatingSummary[]> {
    if (isMockMode()) return viaMock(() => mock.mockTrainerCourses());
    const response = await api.get<RatingSummary[]>(`${V1}/reviews/trainer/courses`);
    return response.data;
}

export async function getTrainerCourseFeedback(
    courseId: number, sort: ReviewSort = "newest", page = 0, size = 10,
): Promise<CourseFeedback> {
    if (isMockMode()) return viaMock(() => mock.mockTrainerCourseFeedback(courseId, sort, page, size));
    const response = await api.get<CourseFeedback>(`${V1}/reviews/trainer/courses/${courseId}`, {
        params: { sort, page, size },
    });
    return response.data;
}

// ---------- errors ----------

export interface ReviewError {
    status: number | null;
    code: string | null;
    message: string;
}

const STATUS_MESSAGES: Record<number, string> = {
    400: "Please check your rating and comment.",
    401: "Please sign in first.",
    403: "You are not allowed to do this.",
    404: "We couldn't find that.",
    409: "This was already done.",
};

/** Friendly messages for the codes the backend (and the mock) send. */
const CODE_MESSAGES: Record<string, string> = {
    DUPLICATE_REVIEW: "You have already reviewed this course.",
    ENROLMENT_NOT_COMPLETED: "You can review a course only after completing it.",
    NOT_ENROLMENT_OWNER: "You can only review your own enrolments.",
    NOT_REVIEW_OWNER: "You can only change your own reviews.",
    NOT_COURSE_TRAINER: "You can only see feedback for your own courses.",
    INVALID_STATUS_TRANSITION: "This review was already moderated.",
    FEEDBACK_REQUEST_ALREADY_OPEN: "This course already has an open feedback request.",
    FEEDBACK_REQUEST_CLOSED: "This feedback request is closed.",
    DUPLICATE_FEEDBACK: "You have already answered this feedback request.",
    NOT_ENROLLED_IN_COURSE: "Only learners of this course can answer this request.",
    NOT_REQUEST_OWNER: "You can only see your own feedback requests.",
    UNAUTHENTICATED: "Please sign in first.",
    ACCESS_DENIED: "Your role cannot open this page.",
};

const FALLBACK = "Something went wrong. Please try again.";

/** Turns API, mock or network errors into { status, code, message } a page can show. */
export function toReviewError(error: unknown): ReviewError {
    if (error instanceof mock.MockApiError) {
        return { status: error.status, code: error.code, message: CODE_MESSAGES[error.code] ?? error.message };
    }
    if (axios.isAxiosError<{ code?: string; message?: string }>(error)) {
        if (!error.response) {
            return { status: null, code: null, message: "Unable to connect to the server. Please try again later." };
        }
        const { status, data } = error.response;
        const code = data?.code ?? null;
        const message = (code && CODE_MESSAGES[code]) || data?.message || STATUS_MESSAGES[status] || FALLBACK;
        return { status, code, message };
    }
    return { status: null, code: null, message: FALLBACK };
}

export function getReviewErrorMessage(error: unknown): string {
    return toReviewError(error).message;
}
