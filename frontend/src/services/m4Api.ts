// Module 4 API service: every enrolment, assessment and attempt call lives here,
// so the screens never talk to axios directly.
//
// M4 endpoints use the existing M1 Axios client, which attaches the authenticated M1 JWT.
//
// Set NEXT_PUBLIC_M4_MOCK=true only for the explicit in-memory demo/test mode.

import axios from "axios";
import api from "./api";
import { M4ApiError } from "./m4Errors";
import { m4Mock } from "./m4Mock";
import { AUTH_CHANGED_EVENT, getDemoRole, parseRole, ROLES, setDemoRole, type Role } from "./m4DemoRole";
export { AUTH_CHANGED_EVENT, getDemoRole, parseRole, ROLES, setDemoRole };
export type { Role };

export { M4ApiError };
import type {
  ApiErrorBody,
  AssessmentAttemptResponse,
  AssessmentResponse,
  AttemptResultResponse,
  CreateAssessmentRequest,
  EnrolmentResponse,
  AssessmentSummaryResponse,
  PageResponse,
  SubmitAttemptRequest,
} from "./m4Types";

const BASE = "/api/v1";

export function isMockMode(): boolean {
  return process.env.NEXT_PUBLIC_M4_MOCK === "true";
}

const FALLBACK_MESSAGES: Record<number, string> = {
  400: "Some of the details are not valid.",
  401: "Please sign in again.",
  403: "You don't have access to this.",
  404: "We couldn't find that.",
  409: "That conflicts with the current state.",
};

export function toM4ApiError(err: unknown): M4ApiError {
  if (err instanceof M4ApiError) return err;
  if (axios.isAxiosError(err)) {
    if (!err.response) {
      return new M4ApiError(0, "Can't reach the server. Check that the backend is running.");
    }
    const body = (err.response.data ?? {}) as Partial<ApiErrorBody>;
    const status = err.response.status;
    return new M4ApiError(
      status,
      body.message || FALLBACK_MESSAGES[status] || "Something went wrong. Please try again.",
      body.code,
      body.fieldErrors ?? [],
    );
  }
  return new M4ApiError(500, "Something went wrong. Please try again.");
}

async function call<T>(fn: () => Promise<{ data: T }>): Promise<T> {
  try {
    const res = await fn();
    return res.data;
  } catch (err) {
    throw toM4ApiError(err);
  }
}

// ---------------------------------------------------------------- Enrolments

/** 1. POST /courses/{courseId}/enrolments → 201. 409 ENROLMENT_DUPLICATE / COURSE_NOT_PUBLISHED. */
export function enrolInCourse(courseId: number): Promise<EnrolmentResponse> {
  if (isMockMode()) return m4Mock.enrolInCourse(courseId);
  return call(() => api.post<EnrolmentResponse>(`${BASE}/courses/${courseId}/enrolments`, null));
}

/** 2. GET /enrolments/me (paged). */
export function getMyEnrolments(page = 0, size = 20): Promise<PageResponse<EnrolmentResponse>> {
  if (isMockMode()) return m4Mock.getMyEnrolments(page, size);
  return call(() =>
    api.get<PageResponse<EnrolmentResponse>>(`${BASE}/enrolments/me`, { params: { page, size } }),
  );
}

/** 11. GET /courses/{courseId}/enrolments (course trainer / admin), paged, newest first. */
export function getCourseEnrolments(courseId: number, page = 0, size = 20): Promise<PageResponse<EnrolmentResponse>> {
  if (isMockMode()) return m4Mock.getCourseEnrolments(courseId, page, size);
  return call(() =>
    api.get<PageResponse<EnrolmentResponse>>(`${BASE}/courses/${courseId}/enrolments`, { params: { page, size } }),
  );
}

/** 3. GET /enrolments/{id}. */
export function getEnrolment(id: number): Promise<EnrolmentResponse> {
  if (isMockMode()) return m4Mock.getEnrolment(id);
  return call(() => api.get<EnrolmentResponse>(`${BASE}/enrolments/${id}`));
}

// --------------------------------------------------------------- Assessments

/** 4. POST /courses/{courseId}/assessments (trainer / admin). */
export function createAssessment(courseId: number, body: CreateAssessmentRequest): Promise<AssessmentResponse> {
  if (isMockMode()) return m4Mock.createAssessment(courseId, body);
  return call(() =>
    api.post<AssessmentResponse>(`${BASE}/courses/${courseId}/assessments`, body),
  );
}

/** 5. PATCH /assessments/{id}/publish (trainer / admin). */
export function publishAssessment(id: number): Promise<AssessmentResponse> {
  if (isMockMode()) return m4Mock.publishAssessment(id);
  return call(() => api.patch<AssessmentResponse>(`${BASE}/assessments/${id}/publish`, null));
}

/** 6. GET /courses/{courseId}/assessments. Owner/admin see all; enrolled learners see published only. */
export function getCourseAssessments(courseId: number): Promise<AssessmentSummaryResponse[]> {
  if (isMockMode()) return m4Mock.getCourseAssessments(courseId);
  return call(() =>
    api.get<AssessmentSummaryResponse[]>(`${BASE}/courses/${courseId}/assessments`),
  );
}

/** 7. GET /assessments/{id}. Learners get correct = null on every option. */
export function getAssessment(id: number): Promise<AssessmentResponse> {
  if (isMockMode()) return m4Mock.getAssessment(id);
  return call(() => api.get<AssessmentResponse>(`${BASE}/assessments/${id}`));
}

// ------------------------------------------------------------------ Attempts

/** 8. POST /assessments/{id}/attempts → 201 scored result. */
export function submitAttempt(assessmentId: number, body: SubmitAttemptRequest): Promise<AttemptResultResponse> {
  if (isMockMode()) return m4Mock.submitAttempt(assessmentId, body);
  return call(() =>
    api.post<AttemptResultResponse>(`${BASE}/assessments/${assessmentId}/attempts`, body),
  );
}

/** 9. GET /assessments/{id}/attempts/me. */
export function getMyAttempts(assessmentId: number): Promise<AttemptResultResponse[]> {
  if (isMockMode()) return m4Mock.getMyAttempts(assessmentId);
  return call(() =>
    api.get<AttemptResultResponse[]>(`${BASE}/assessments/${assessmentId}/attempts/me`),
  );
}

/** 9b. GET /assessments/{id}/attempts — every learner's attempts (course trainer or admin). */
export function getAssessmentAttempts(assessmentId: number): Promise<AssessmentAttemptResponse[]> {
  if (isMockMode()) return m4Mock.getAssessmentAttempts(assessmentId);
  return call(() =>
    api.get<AssessmentAttemptResponse[]>(`${BASE}/assessments/${assessmentId}/attempts`),
  );
}

/** 10. GET /attempts/{id}. */
export function getAttempt(attemptId: number): Promise<AttemptResultResponse> {
  if (isMockMode()) return m4Mock.getAttempt(attemptId);
  return call(() => api.get<AttemptResultResponse>(`${BASE}/attempts/${attemptId}`));
}

// --------------------------------------------------------------------- Roles

/**
 * Demo helper for the in-memory service only. Live UI role checks use M1 AuthContext.
 */
export function getCurrentRoles(): Role[] {
  if (isMockMode()) return [getDemoRole()];
  return [];
}
