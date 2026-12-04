// Module 4 API service: every enrolment, assessment and attempt call lives here,
// so the screens never talk to axios directly.
//
// All 10 M4 endpoints are built in the backend (see backend/docs/M4-enrolment-assessment-design.md).
// Requests go to /api/v1/... on the frontend's own origin; next.config.ts forwards them
// to the Spring Boot backend (BACKEND_URL, default http://localhost:8080), so no CORS setup is needed.
//
// Set NEXT_PUBLIC_M4_MOCK=true to run the screens against in-memory demo data
// (see m4Mock.ts) when the backend or M1's login isn't available.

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
  AssessmentResponse,
  AttemptResultResponse,
  CreateAssessmentRequest,
  EnrolmentResponse,
  AssessmentSummaryResponse,
  PageResponse,
  SubmitAttemptRequest,
} from "./m4Types";

const BASE = "/api/v1";

/** Key the JWT is read from. Agree the final key with M1 (Identity). */
export const TOKEN_STORAGE_KEY = "accessToken";

export function getToken(): string | null {
  return typeof window === "undefined" ? null : window.localStorage.getItem(TOKEN_STORAGE_KEY);
}

/** Decodes a JWT payload without checking the signature (the backend does that). Null if malformed. */
export function decodeTokenPayload(token: string): Record<string, unknown> | null {
  try {
    const part = token.split(".")[1];
    if (!part) return null;
    const json = atob(part.replace(/-/g, "+").replace(/_/g, "/"));
    const payload: unknown = JSON.parse(json);
    return payload && typeof payload === "object" ? (payload as Record<string, unknown>) : null;
  } catch {
    return null;
  }
}

/** True when the token has an `exp` claim in the past. Tokens without `exp` are left to the backend. */
export function isTokenExpired(token: string, nowMs: number = Date.now()): boolean {
  const exp = decodeTokenPayload(token)?.exp;
  return typeof exp === "number" && exp * 1000 <= nowMs;
}


export function setToken(token: string | null) {
  if (typeof window === "undefined") return;
  if (token) window.localStorage.setItem(TOKEN_STORAGE_KEY, token);
  else window.localStorage.removeItem(TOKEN_STORAGE_KEY);
  window.dispatchEvent(new Event(AUTH_CHANGED_EVENT));
}

export function isMockMode(): boolean {
  return process.env.NEXT_PUBLIC_M4_MOCK === "true";
}

function authHeaders(): Record<string, string> {
  const token = getToken();
  // An expired token would only earn a 401, so don't send it; the screen then shows "sign in".
  return token && !isTokenExpired(token) ? { Authorization: `Bearer ${token}` } : {};
}

/** True when the dev-only demo sign-in buttons should show (backend running with the m4demo profile). */
export function isDemoLoginEnabled(): boolean {
  return !isMockMode() && process.env.NEXT_PUBLIC_M4_DEMO_LOGIN === "true";
}

/**
 * TEMPORARY, DEV ONLY: asks the backend's m4demo profile for a signed token
 * (POST /api/v1/dev/m4-token) and stores it. Stands in for M1's login; delete with LoginStub.
 */
/** Seeded users from backend/docs/demo/m4-demo-seed.sql, one per role. */
export const DEMO_USER_FOR_ROLE: Record<Role, number> = { TRAINER: 9001, LEARNER: 9002, ADMIN: 9003 };

/**
 * Demo sign-in by role name. Sample-data mode: switches the pretend role.
 * Live demo mode: fetches a token for that role's seeded user.
 */
export async function signInAsRole(role: Role): Promise<void> {
  if (isMockMode()) {
    setDemoRole(role);
    return;
  }
  await requestDemoToken(DEMO_USER_FOR_ROLE[role], [role]);
}

export async function requestDemoToken(userId: number, roles: Role[]): Promise<string> {
  const res = await call(() =>
    api.post<{ accessToken: string }>(`${BASE}/dev/m4-token`, { userId, roles }),
  );
  setToken(res.accessToken);
  return res.accessToken;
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
  return call(() => api.post<EnrolmentResponse>(`${BASE}/courses/${courseId}/enrolments`, null, { headers: authHeaders() }));
}

/** 2. GET /enrolments/me (paged). */
export function getMyEnrolments(page = 0, size = 20): Promise<PageResponse<EnrolmentResponse>> {
  if (isMockMode()) return m4Mock.getMyEnrolments(page, size);
  return call(() =>
    api.get<PageResponse<EnrolmentResponse>>(`${BASE}/enrolments/me`, { params: { page, size }, headers: authHeaders() }),
  );
}

/** 11. GET /courses/{courseId}/enrolments (course trainer / admin), paged, newest first. */
export function getCourseEnrolments(courseId: number, page = 0, size = 20): Promise<PageResponse<EnrolmentResponse>> {
  if (isMockMode()) return m4Mock.getCourseEnrolments(courseId, page, size);
  return call(() =>
    api.get<PageResponse<EnrolmentResponse>>(`${BASE}/courses/${courseId}/enrolments`, { params: { page, size }, headers: authHeaders() }),
  );
}

/** 3. GET /enrolments/{id}. */
export function getEnrolment(id: number): Promise<EnrolmentResponse> {
  if (isMockMode()) return m4Mock.getEnrolment(id);
  return call(() => api.get<EnrolmentResponse>(`${BASE}/enrolments/${id}`, { headers: authHeaders() }));
}

// --------------------------------------------------------------- Assessments

/** 4. POST /courses/{courseId}/assessments (trainer / admin). */
export function createAssessment(courseId: number, body: CreateAssessmentRequest): Promise<AssessmentResponse> {
  if (isMockMode()) return m4Mock.createAssessment(courseId, body);
  return call(() =>
    api.post<AssessmentResponse>(`${BASE}/courses/${courseId}/assessments`, body, { headers: authHeaders() }),
  );
}

/** 5. PATCH /assessments/{id}/publish (trainer / admin). */
export function publishAssessment(id: number): Promise<AssessmentResponse> {
  if (isMockMode()) return m4Mock.publishAssessment(id);
  return call(() => api.patch<AssessmentResponse>(`${BASE}/assessments/${id}/publish`, null, { headers: authHeaders() }));
}

/** 6. GET /courses/{courseId}/assessments. Owner/admin see all; enrolled learners see published only. */
export function getCourseAssessments(courseId: number): Promise<AssessmentSummaryResponse[]> {
  if (isMockMode()) return m4Mock.getCourseAssessments(courseId);
  return call(() =>
    api.get<AssessmentSummaryResponse[]>(`${BASE}/courses/${courseId}/assessments`, { headers: authHeaders() }),
  );
}

/** 7. GET /assessments/{id}. Learners get correct = null on every option. */
export function getAssessment(id: number): Promise<AssessmentResponse> {
  if (isMockMode()) return m4Mock.getAssessment(id);
  return call(() => api.get<AssessmentResponse>(`${BASE}/assessments/${id}`, { headers: authHeaders() }));
}

// ------------------------------------------------------------------ Attempts

/** 8. POST /assessments/{id}/attempts → 201 scored result. */
export function submitAttempt(assessmentId: number, body: SubmitAttemptRequest): Promise<AttemptResultResponse> {
  if (isMockMode()) return m4Mock.submitAttempt(assessmentId, body);
  return call(() =>
    api.post<AttemptResultResponse>(`${BASE}/assessments/${assessmentId}/attempts`, body, { headers: authHeaders() }),
  );
}

/** 9. GET /assessments/{id}/attempts/me. */
export function getMyAttempts(assessmentId: number): Promise<AttemptResultResponse[]> {
  if (isMockMode()) return m4Mock.getMyAttempts(assessmentId);
  return call(() =>
    api.get<AttemptResultResponse[]>(`${BASE}/assessments/${assessmentId}/attempts/me`, { headers: authHeaders() }),
  );
}

/** 10. GET /attempts/{id}. */
export function getAttempt(attemptId: number): Promise<AttemptResultResponse> {
  if (isMockMode()) return m4Mock.getAttempt(attemptId);
  return call(() => api.get<AttemptResultResponse>(`${BASE}/attempts/${attemptId}`, { headers: authHeaders() }));
}

// --------------------------------------------------------------------- Roles

/**
 * Best-effort read of the signed-in user's roles from the JWT payload, only to
 * decide which buttons to show. The backend still enforces every rule.
 * In sample-data mode it is the role picked on /login (ADMIN by default).
 */
export function getCurrentRoles(): Role[] {
  if (isMockMode()) return [getDemoRole()];
  const token = getToken();
  if (!token || isTokenExpired(token)) return [];
  const payload = decodeTokenPayload(token);
  if (!payload) return [];
  // Claim name is an M1 decision; these cover the usual choices ("roles" is what the m4demo profile issues).
  const raw: unknown = payload.roles ?? payload.role ?? payload.authorities ?? payload.scope ?? [];
  const list = Array.isArray(raw) ? raw : String(raw).split(/[ ,]+/);
  return list
    .map((r) => String(r).replace(/^(SCOPE_)?ROLE_/, "").toUpperCase())
    .filter((r): r is Role => r === "ADMIN" || r === "TRAINER" || r === "LEARNER");
}
