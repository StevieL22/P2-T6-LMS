// Types for the Assessment module. They mirror the backend DTOs in com.revature.lms.assessment exactly.

export type UserRole = "ADMIN" | "TRAINER" | "LEARNER";

export interface CurrentUser {
    userId: number;
    role: UserRole;
}

export type AssessmentStatus = "DRAFT" | "PUBLISHED" | "CLOSED" | "ARCHIVED";
export type QuestionType = "SINGLE_CHOICE" | "TRUE_FALSE" | "CODING";
export type CodeLanguage = "JAVA";
/** How one run of the learner's program ended. */
export type RunOutcome = "OK" | "TIMEOUT" | "RUNTIME_ERROR" | "OUTPUT_LIMIT";
export type AttemptStatus = "IN_PROGRESS" | "SUBMITTED" | "EXPIRED";
export type LifecycleAction = "publish" | "close" | "reopen" | "archive";

/** correct is only present for the course trainer / admin. Learners never receive it. */
export interface OptionView {
    id: number;
    text: string;
    position: number;
    correct?: boolean;
}

/** One test of a CODING question: input goes to stdin, the program must print expectedOutput. */
export interface TestCaseView {
    input: string;
    expectedOutput: string;
    /** Only for the course trainer / admin (learners only ever receive samples). */
    sample?: boolean;
}

/**
 * CODING questions have no options. Learners get language, starterCode, sampleTests and hiddenTestCount
 * (how many hidden tests, never what they are); the course trainer gets testCases (all of them) instead.
 */
export interface QuestionView {
    id: number;
    prompt: string;
    type: QuestionType;
    points: number;
    position: number;
    options: OptionView[];
    language?: CodeLanguage;
    starterCode?: string | null;
    sampleTests?: TestCaseView[];
    hiddenTestCount?: number;
    testCases?: TestCaseView[];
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

export interface TestCaseRequest {
    input: string;
    expectedOutput: string;
    /** true = shown to learners; false = hidden (only run on submit). */
    sample: boolean;
}

/** Choice questions: options. CODING questions: options = [], plus language, starterCode and testCases. */
export interface QuestionRequest {
    prompt: string;
    type: QuestionType;
    points: number;
    options: OptionRequest[];
    language?: CodeLanguage | null;
    starterCode?: string | null;
    testCases?: TestCaseRequest[];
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

/**
 * Whether the learner's OWN answer was right. Never says which option was correct.
 * CODING answers: selectedOptionId is null; code is the learner's own code and testsPassed/testsTotal
 * count ALL tests (hidden ones included) - their inputs and outputs are never sent.
 */
export interface AnswerResult {
    questionId: number;
    selectedOptionId: number | null;
    correct: boolean;
    pointsAwarded: number;
    code?: string;
    testsPassed?: number;
    testsTotal?: number;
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

/** Each answer has EITHER selectedOptionId (choice question) OR code (CODING question). */
export interface SubmitAnswer {
    questionId: number;
    selectedOptionId?: number;
    code?: string;
}

export interface SubmitAttemptRequest {
    answers: SubmitAnswer[];
}

export interface RunCodeRequest {
    code: string;
}

/** "Run samples": the SAMPLE tests only, with what the program printed. */
export interface SampleResult {
    number: number;
    input: string;
    expectedOutput: string;
    actualOutput: string;
    passed: boolean;
    outcome: RunOutcome;
}

export interface RunSamplesResponse {
    compiled: boolean;
    compileError: string | null;
    results: SampleResult[];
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
    codeMax: 20_000,
    testCasesMax: 20,
} as const;

export const SUBMIT_GRACE_MS = 30_000;
