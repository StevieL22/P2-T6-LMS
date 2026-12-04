// Types for the Assessment module. They mirror the backend DTOs in com.revature.lms.assessment exactly.

export type UserRole = "ADMIN" | "TRAINER" | "LEARNER";

export interface CurrentUser {
    userId: number;
    role: UserRole;
}

export type AssessmentStatus = "DRAFT" | "PUBLISHED" | "CLOSED" | "ARCHIVED";
export type QuestionType = "SINGLE_CHOICE" | "TRUE_FALSE";
export type AttemptStatus = "IN_PROGRESS" | "SUBMITTED" | "EXPIRED";
export type LifecycleAction = "publish" | "close" | "reopen" | "archive";

/** correct is only present for the course trainer / admin. Learners never receive it. */
export interface OptionView {
    id: number;
    text: string;
    position: number;
    correct?: boolean;
}

export interface QuestionView {
    id: number;
    prompt: string;
    type: QuestionType;
    points: number;
    position: number;
    options: OptionView[];
}

export interface Assessment {
    id: number;
    courseId: number;
    title: string;
    description: string | null;
    passingScore: number;
    maxAttempts: number;
    timeLimitMinutes: number | null;
    dueAt: string | null;
    status: AssessmentStatus;
    acceptingAttempts: boolean;
    totalPoints: number;
    publishedAt: string | null;
    questions: QuestionView[];
}

export interface AssessmentSummary {
    id: number;
    courseId: number;
    title: string;
    status: AssessmentStatus;
    acceptingAttempts: boolean;
    passingScore: number;
    maxAttempts: number;
    timeLimitMinutes: number | null;
    dueAt: string | null;
    questionCount: number;
    totalPoints: number;
    publishedAt: string | null;
}

export interface OptionRequest {
    text: string;
    correct: boolean;
}

export interface QuestionRequest {
    prompt: string;
    type: QuestionType;
    points: number;
    options: OptionRequest[];
}

/** Used for both create (POST) and edit draft (PUT). */
export interface CreateAssessmentRequest {
    title: string;
    description: string | null;
    passingScore: number;
    maxAttempts: number;
    timeLimitMinutes: number | null;
    dueAt: string | null;
    questions: QuestionRequest[];
}

export interface UpdateSettingsRequest {
    maxAttempts: number;
    timeLimitMinutes: number | null;
    dueAt: string | null;
}

export interface AttemptStart {
    attemptId: number;
    assessmentId: number;
    attemptNumber: number;
    maxAttempts: number;
    startedAt: string;
    /** Set by the SERVER; null = no time limit. The page's countdown only displays it. */
    deadlineAt: string | null;
    resumed: boolean;
    assessment: Assessment;
}

/** Whether the learner's OWN choice was right. Never says which option was correct. */
export interface AnswerResult {
    questionId: number;
    selectedOptionId: number;
    correct: boolean;
    pointsAwarded: number;
}

export interface AttemptResult {
    attemptId: number;
    assessmentId: number;
    userId: number;
    attemptNumber: number;
    status: AttemptStatus;
    startedAt: string;
    deadlineAt: string | null;
    submittedAt: string | null;
    score: number | null;
    earnedPoints: number | null;
    totalPoints: number | null;
    passingScore: number;
    passed: boolean | null;
    answers: AnswerResult[];
}

export interface SubmitAttemptRequest {
    answers: { questionId: number; selectedOptionId: number }[];
}

export interface PageResponse<T> {
    content: T[];
    page: number;
    size: number;
    totalElements: number;
    totalPages: number;
}

export interface FieldError {
    field: string;
    message: string;
}

/** The backend's error format (also used for mock and network errors). */
export interface ApiError {
    timestamp: string | null;
    status: number;
    code: string;
    message: string;
    path: string | null;
    fieldErrors: FieldError[];
    traceId: string | null;
}

/** Same limits as the backend's validation annotations. */
export const LIMITS = {
    titleMax: 255,
    passingScore: { min: 0, max: 100 },
    maxAttempts: { min: 1, max: 10 },
    timeLimitMinutes: { min: 1, max: 600 },
    points: { min: 1, max: 100 },
    options: { min: 2, max: 6 },
    questionsMax: 50,
} as const;

export const SUBMIT_GRACE_MS = 30_000;
