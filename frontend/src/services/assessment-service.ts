import axios from "axios";

import api from "@/services/api";
import { authHeaders, getCurrentUser } from "@/services/assessment-session";
import {
    MockApiError,
    mockAssessmentAttempts,
    mockChangeStatus,
    mockCreateAssessment,
    mockDeleteAssessment,
    mockGetAssessment,
    mockGetAttempt,
    mockListForCourse,
    mockMyAttempts,
    mockRunSamples,
    mockStartAttempt,
    mockSubmitAttempt,
    mockUpdateDraft,
    mockUpdateSettings,
} from "@/services/mocks/assessments.mock";
import type {
    ApiError,
    Assessment,
    AssessmentSummary,
    AttemptResult,
    AttemptStart,
    CreateAssessmentRequest,
    LifecycleAction,
    PageResponse,
    RunSamplesResponse,
    SubmitAttemptRequest,
    UpdateSettingsRequest,
} from "@/types/assessment";

// Every call of the Assessment module goes through here. Paths match the backend controllers exactly.
// With NEXT_PUBLIC_USE_MOCKS=true the in-memory mock answers instead, as the current dev user.
// The shared axios client (api.ts) has no login header, so each call adds the Bearer token itself.

const V1 = "/api/v1";

export function isMockMode(): boolean {
    return process.env.NEXT_PUBLIC_USE_MOCKS === "true";
}

function withAuth(extra: Record<string, unknown> = {}) {
    return { headers: authHeaders(), ...extra };
}

/** Mock mode: run the mock as the current dev user. Real mode: call the API and return the body. */
async function call<T>(mock: () => T, real: () => Promise<{ data: T }>): Promise<T> {
    if (isMockMode()) {
        return mock();
    }
    return (await real()).data;
}

// ------------------------------------------------------------------ quizzes

export function listCourseAssessments(courseId: number): Promise<AssessmentSummary[]> {
    return call(() => mockListForCourse(getCurrentUser(), courseId),
        () => api.get<AssessmentSummary[]>(`${V1}/courses/${courseId}/assessments`, withAuth()));
}

export function getAssessment(assessmentId: number): Promise<Assessment> {
    return call(() => mockGetAssessment(getCurrentUser(), assessmentId),
        () => api.get<Assessment>(`${V1}/assessments/${assessmentId}`, withAuth()));
}

export function createAssessment(courseId: number, request: CreateAssessmentRequest): Promise<Assessment> {
    return call(() => mockCreateAssessment(getCurrentUser(), courseId, request),
        () => api.post<Assessment>(`${V1}/courses/${courseId}/assessments`, request, withAuth()));
}

export function updateDraft(assessmentId: number, request: CreateAssessmentRequest): Promise<Assessment> {
    return call(() => mockUpdateDraft(getCurrentUser(), assessmentId, request),
        () => api.put<Assessment>(`${V1}/assessments/${assessmentId}`, request, withAuth()));
}

export function updateSettings(assessmentId: number, settings: UpdateSettingsRequest): Promise<Assessment> {
    return call(() => mockUpdateSettings(getCurrentUser(), assessmentId, settings),
        () => api.patch<Assessment>(`${V1}/assessments/${assessmentId}/settings`, settings, withAuth()));
}

/** publish / close / reopen / archive - PATCH with no body. */
export function changeAssessmentStatus(assessmentId: number, action: LifecycleAction): Promise<Assessment> {
    return call(() => mockChangeStatus(getCurrentUser(), assessmentId, action),
        () => api.patch<Assessment>(`${V1}/assessments/${assessmentId}/${action}`, null, withAuth()));
}

export async function deleteAssessment(assessmentId: number): Promise<void> {
    await call(() => mockDeleteAssessment(getCurrentUser(), assessmentId),
        () => api.delete<void>(`${V1}/assessments/${assessmentId}`, withAuth()));
}

// ------------------------------------------------------------------ attempts

/** Starts an attempt, or resumes my open one (resumed = true). The server sets the deadline. */
export function startAttempt(assessmentId: number): Promise<AttemptStart> {
    return call(() => mockStartAttempt(getCurrentUser(), assessmentId),
        () => api.post<AttemptStart>(`${V1}/assessments/${assessmentId}/attempts`, null, withAuth()));
}

export function submitAttempt(attemptId: number, request: SubmitAttemptRequest): Promise<AttemptResult> {
    return call(() => mockSubmitAttempt(getCurrentUser(), attemptId, request),
        () => api.post<AttemptResult>(`${V1}/attempts/${attemptId}/submit`, request, withAuth()));
}

/** CODING question: run my current code against its SAMPLE tests (nothing is saved). */
export function runSamples(attemptId: number, questionId: number, code: string): Promise<RunSamplesResponse> {
    return call(() => mockRunSamples(getCurrentUser(), attemptId, questionId, { code }),
        () => api.post<RunSamplesResponse>(`${V1}/attempts/${attemptId}/questions/${questionId}/run`, { code }, withAuth()));
}

export function getMyAttempts(assessmentId: number): Promise<AttemptResult[]> {
    return call(() => mockMyAttempts(getCurrentUser(), assessmentId),
        () => api.get<AttemptResult[]>(`${V1}/assessments/${assessmentId}/attempts/me`, withAuth()));
}

export function getAttempt(attemptId: number): Promise<AttemptResult> {
    return call(() => mockGetAttempt(getCurrentUser(), attemptId),
        () => api.get<AttemptResult>(`${V1}/attempts/${attemptId}`, withAuth()));
}

export function getAssessmentAttempts(assessmentId: number, page: number, size: number)
    : Promise<PageResponse<AttemptResult>> {
    return call(() => mockAssessmentAttempts(getCurrentUser(), assessmentId, page, size),
        () => api.get<PageResponse<AttemptResult>>(`${V1}/assessments/${assessmentId}/attempts`,
            withAuth({ params: { page, size } })));
}

// ------------------------------------------------------------------ errors

const STATUS_MESSAGES: Record<number, string> = {
    401: "Please sign in again to continue.",
    403: "You do not have permission to do this.",
    404: "The requested item was not found.",
};
const FALLBACK = "Something went wrong. Please try again.";

function apiError(status: number, code: string, message: string): ApiError {
    return { timestamp: null, status, code, message, path: null, fieldErrors: [], traceId: null };
}

function isApiErrorBody(data: unknown): data is ApiError {
    return typeof data === "object" && data !== null && "code" in data && "message" in data;
}

/** Turns any failure (backend ApiError, mock error, network problem, anything else) into the ApiError shape. */
export function toApiError(error: unknown): ApiError {
    if (error instanceof MockApiError) {
        return { ...apiError(error.status, error.code, error.message), fieldErrors: error.fieldErrors };
    }
    if (axios.isAxiosError(error)) {
        if (!error.response) {
            return apiError(0, "NETWORK_ERROR", "Unable to connect to the server. Please try again later.");
        }
        const { status, data } = error.response;
        if (isApiErrorBody(data)) {
            return { ...apiError(status, data.code, data.message), ...data };
        }
        return apiError(status, `HTTP_${status}`, STATUS_MESSAGES[status] ?? FALLBACK);
    }
    return apiError(0, "UNKNOWN_ERROR", FALLBACK);
}
