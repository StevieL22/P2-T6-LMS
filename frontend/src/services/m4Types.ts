// Types for Module 4 (Enrolment & Assessment).
// These mirror the backend DTOs in com.revature.lms.enrolment.dto and the
// contract in backend/docs/M4-enrolment-assessment-design.md.

export type EnrolmentStatus = "ACTIVE" | "COMPLETED" | "CANCELLED";
export type AssessmentStatus = "DRAFT" | "PUBLISHED" | "ARCHIVED";
export type QuestionType = "SINGLE_CHOICE" | "TRUE_FALSE";

export interface EnrolmentResponse {
  id: number;
  /** The enrolled learner's user id. */
  learnerId: number;
  courseId: number;
  courseTitle: string;
  courseDescription?: string | null;
  courseStatus?: string;
  status: EnrolmentStatus;
  enrolledAt: string;
  completedAt: string | null;
}

/** PageResponse returned by GET /enrolments/me. */
export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface OptionView {
  id: number;
  text: string;
  order: number;
  /** Always null for learners, filled in for the owning trainer or an admin. */
  correct: boolean | null;
}

export interface QuestionView {
  id: number;
  text: string;
  type: QuestionType;
  points: number;
  order: number;
  options: OptionView[];
}

export interface AssessmentResponse {
  id: number;
  courseId: number;
  title: string;
  description: string | null;
  passMarkPercent: number;
  timeLimitMinutes: number | null;
  maxAttempts: number | null;
  status: AssessmentStatus;
  questions: QuestionView[];
}

/** One row of GET /courses/{courseId}/assessments (no questions). */
export interface AssessmentSummaryResponse {
  id: number;
  courseId: number;
  title: string;
  description: string | null;
  passMarkPercent: number;
  timeLimitMinutes: number | null;
  maxAttempts: number | null;
  status: AssessmentStatus;
  questionCount: number;
}

export interface OptionRequest {
  text: string;
  correct: boolean;
}

export interface QuestionRequest {
  text: string;
  type: QuestionType;
  points: number;
  options: OptionRequest[];
}

export interface CreateAssessmentRequest {
  title: string;
  description: string;
  passMarkPercent: number;
  timeLimitMinutes: number | null;
  maxAttempts: number | null;
  questions: QuestionRequest[];
}

export interface SubmitAttemptRequest {
  answers: { questionId: number; selectedOptionId: number }[];
}

export interface QuestionResult {
  questionId: number;
  selectedOptionId: number | null;
  correct: boolean;
  pointsAwarded: number;
}

export interface AttemptResultResponse {
  attemptId: number;
  assessmentId: number;
  attemptNumber: number;
  score: number;
  maxScore: number;
  scorePercent: number;
  passed: boolean;
  submittedAt: string;
  questionResults: QuestionResult[];
}

/** One row of GET /assessments/{id}/attempts (course trainer or admin). */
export interface AssessmentAttemptResponse {
  attemptId: number;
  assessmentId: number;
  learnerId: number;
  learnerName: string | null;
  learnerEmail: string | null;
  attemptNumber: number;
  score: number;
  maxScore: number;
  scorePercent: number;
  passed: boolean;
  submittedAt: string;
}

/** Shared error shape: timestamp, status, code, message, path, fieldErrors, traceId. */
export interface ApiErrorBody {
  timestamp?: string;
  status: number;
  code?: string;
  message?: string;
  path?: string;
  fieldErrors?: { field: string; message: string }[];
  traceId?: string;
}
