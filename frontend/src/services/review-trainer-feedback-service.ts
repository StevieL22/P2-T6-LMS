import api from "@/services/api";
import * as mock from "@/services/mocks/review-trainer-feedback.mock";
import { isMockMode } from "@/services/review-service";
import type {
    FeedbackRequestCreate,
    FeedbackSubmission,
    FeedbackThanks,
    InsightFilters,
    LearnerFeedbackRequest,
    TeachingFeedback,
    TrainerFeedbackCourse,
    TrainerInsight,
    TrainerInsightDetail,
} from "@/types/review-trainer-feedback";

// Private Trainer Feedback calls. Real mode: the shared axios client (@/services/api adds the Bearer token).
// Mock mode (NEXT_PUBLIC_USE_MOCKS=true): the in-memory mock with the same rules and error codes.
// Errors are turned into friendly text by toReviewError / getReviewErrorMessage in review-service.

const BASE = "/api/v1/trainer-feedback";

async function viaMock<T>(call: () => T): Promise<T> {
    return call();
}

// ---------- trainer ----------

export async function getTrainerFeedbackCourses(): Promise<TrainerFeedbackCourse[]> {
    if (isMockMode()) return viaMock(mock.mockTrainerFeedbackCourses);
    return (await api.get<TrainerFeedbackCourse[]>(`${BASE}/trainer/courses`)).data;
}

export async function getMyTeachingFeedback(): Promise<TeachingFeedback[]> {
    if (isMockMode()) return viaMock(mock.mockMyTeachingFeedback);
    return (await api.get<TeachingFeedback[]>(`${BASE}/trainer/requests`)).data;
}

export async function requestTeachingFeedback(body: FeedbackRequestCreate): Promise<TeachingFeedback> {
    if (isMockMode()) return viaMock(() => mock.mockRequestTeachingFeedback(body));
    return (await api.post<TeachingFeedback>(`${BASE}/trainer/requests`, body)).data;
}

export async function closeFeedbackRequest(requestId: number): Promise<TeachingFeedback> {
    if (isMockMode()) return viaMock(() => mock.mockCloseFeedbackRequest(requestId));
    return (await api.post<TeachingFeedback>(`${BASE}/trainer/requests/${requestId}/close`)).data;
}

export async function getTeachingFeedbackResults(requestId: number): Promise<TeachingFeedback> {
    if (isMockMode()) return viaMock(() => mock.mockTeachingFeedbackResults(requestId));
    return (await api.get<TeachingFeedback>(`${BASE}/trainer/requests/${requestId}/results`)).data;
}

// ---------- learner ----------

export async function getMyFeedbackRequests(): Promise<LearnerFeedbackRequest[]> {
    if (isMockMode()) return viaMock(mock.mockMyFeedbackRequests);
    return (await api.get<LearnerFeedbackRequest[]>(`${BASE}/learner/requests`)).data;
}

export async function submitTeachingFeedback(requestId: number, body: FeedbackSubmission): Promise<FeedbackThanks> {
    if (isMockMode()) return viaMock(() => mock.mockSubmitTeachingFeedback(requestId, body));
    return (await api.post<FeedbackThanks>(`${BASE}/learner/requests/${requestId}/responses`, body)).data;
}

// ---------- admin (read-only) ----------

/** Only the filters that are set become query parameters. */
function params(filters: InsightFilters): Record<string, string | number | boolean> {
    const out: Record<string, string | number | boolean> = {};
    if (filters.courseId) out.courseId = filters.courseId;
    if (filters.from) out.from = filters.from;
    if (filters.to) out.to = filters.to;
    if (filters.flaggedOnly) out.flaggedOnly = true;
    return out;
}

export async function getTrainerInsights(filters: InsightFilters = {}): Promise<TrainerInsight[]> {
    if (isMockMode()) return viaMock(() => mock.mockTrainerInsights(filters));
    return (await api.get<TrainerInsight[]>(`${BASE}/admin/insights`, { params: params(filters) })).data;
}

export async function getTrainerInsightDetail(trainerId: number, filters: InsightFilters = {}): Promise<TrainerInsightDetail> {
    if (isMockMode()) return viaMock(() => mock.mockTrainerInsightDetail(trainerId, filters));
    return (await api.get<TrainerInsightDetail>(`${BASE}/admin/trainers/${trainerId}`, { params: params(filters) })).data;
}
