import type {
    AnswerResult,
    Assessment,
    AssessmentStatus,
    AssessmentSummary,
    AttemptResult,
    AttemptStart,
    CodeLanguage,
    CreateAssessmentRequest,
    CurrentUser,
    FieldError,
    LifecycleAction,
    PageResponse,
    QuestionRequest,
    QuestionType,
    QuestionView,
    RunCodeRequest,
    RunSamplesResponse,
    SubmitAttemptRequest,
    TestCaseRequest,
    UpdateSettingsRequest,
} from "@/types/assessment";
import { LIMITS, SUBMIT_GRACE_MS } from "@/types/assessment";

// In-memory stand-in for the assessment API (NEXT_PUBLIC_USE_MOCKS=true), so every screen works before
// the Identity module's login is merged. It applies the SAME rules, codes and messages as the backend's
// AssessmentService and AttemptService. Every function takes the caller first, like the services do.

/** An error carrying what the real API would send (status + code + message + field errors). */
export class MockApiError extends Error {
    constructor(
        public readonly status: number,
        public readonly code: string,
        message: string,
        public readonly fieldErrors: FieldError[] = [],
    ) {
        super(message);
        this.name = "MockApiError";
    }
}

// ------------------------------------------------------------------ stored data (with answers)

interface StoredOption {
    id: number;
    text: string;
    position: number;
    correct: boolean;
}

interface StoredQuestion {
    id: number;
    prompt: string;
    type: QuestionType;
    points: number;
    position: number;
    options: StoredOption[];
    /** CODING questions only. */
    language?: CodeLanguage | null;
    starterCode?: string | null;
    testCases?: TestCaseRequest[];
}

interface StoredAssessment {
    id: number;
    courseId: number;
    title: string;
    description: string | null;
    passingScore: number;
    maxAttempts: number;
    timeLimitMinutes: number | null;
    dueAt: string | null;
    status: AssessmentStatus;
    active: boolean;
    publishedAt: string | null;
    questions: StoredQuestion[];
}

/** Courses and enrolments belong to other modules; this is just enough of them for the rules. */
const COURSES = [
    { courseId: 1, trainerId: 5 },
    { courseId: 2, trainerId: 5 },
    { courseId: 3, trainerId: 6 },
];
const ACTIVE_ENROLMENTS: Record<number, number[]> = { 7: [1, 2], 8: [1] };

let assessments: StoredAssessment[] = [];
let attempts: AttemptResult[] = [];
let nextId = 1000;

type SeedQuestion = [prompt: string, type: QuestionType, points: number, options: [string, boolean][]];

function seedAssessment(id: number, courseId: number, title: string, status: AssessmentStatus,
                        settings: { passingScore: number; maxAttempts: number; timeLimitMinutes: number | null },
                        description: string, questions: SeedQuestion[]): StoredAssessment {
    return {
        id, courseId, title, description, status, active: true, dueAt: null, ...settings,
        publishedAt: status === "DRAFT" ? null : "2026-11-25T09:00:00.000Z",
        questions: questions.map(([prompt, type, points, options], q) => ({
            id: nextId++, prompt, type, points, position: q + 1,
            options: options.map(([text, correct], o) => ({ id: nextId++, text, correct, position: o + 1 })),
        })),
    };
}

function seedAttempt(assessment: StoredAssessment, userId: number, attemptNumber: number,
                     rightAnswers: boolean[], submittedAt: string): AttemptResult {
    const answers: AnswerResult[] = assessment.questions.map((question, i) => {
        const option = question.options.find((o) => o.correct === rightAnswers[i])!;
        return { questionId: question.id, selectedOptionId: option.id, correct: option.correct,
            pointsAwarded: option.correct ? question.points : 0 };
    });
    const earned = answers.reduce((sum, a) => sum + a.pointsAwarded, 0);
    const total = totalPoints(assessment);
    const score = Math.floor((earned * 100) / total);
    return {
        attemptId: nextId++, assessmentId: assessment.id, userId, attemptNumber, status: "SUBMITTED",
        startedAt: new Date(new Date(submittedAt).getTime() - 10 * 60_000).toISOString(), deadlineAt: null,
        submittedAt, score, earnedPoints: earned, totalPoints: total, passingScore: assessment.passingScore,
        passed: score >= assessment.passingScore, answers,
    };
}

/** Puts the demo data back (used by tests and on first load). */
export function resetAssessmentMocks(): void {
    nextId = 1000;
    const java = seedAssessment(101, 1, "Java Basics Quiz", "PUBLISHED",
        { passingScore: 70, maxAttempts: 3, timeLimitMinutes: 15 }, "Variables, types and operators.", [
            ["Which type holds whole numbers?", "SINGLE_CHOICE", 2, [["int", true], ["String", false], ["boolean", false]]],
            ["Java is statically typed.", "TRUE_FALSE", 1, [["True", true], ["False", false]]],
        ]);
    const oop = seedAssessment(102, 1, "OOP Concepts", "DRAFT",
        { passingScore: 60, maxAttempts: 2, timeLimitMinutes: 20 }, "Classes and objects.", [
            ["Java supports multiple inheritance of classes.", "TRUE_FALSE", 1, [["True", false], ["False", true]]],
            ["Which keyword creates an object?", "SINGLE_CHOICE", 1, [["new", true], ["class", false], ["this", false]]],
        ]);
    const collections = seedAssessment(103, 1, "Collections Quiz", "CLOSED",
        { passingScore: 60, maxAttempts: 2, timeLimitMinutes: null }, "Lists, sets and maps.", [
            ["Which collection keeps insertion order?", "SINGLE_CHOICE", 2, [["ArrayList", true], ["HashSet", false]]],
            ["A HashMap allows duplicate keys.", "TRUE_FALSE", 2, [["True", false], ["False", true]]],
        ]);
    const old = seedAssessment(104, 1, "Old Syntax Quiz", "ARCHIVED",
        { passingScore: 50, maxAttempts: 1, timeLimitMinutes: null }, "Retired quiz.", [
            ["Which loop always runs at least once?", "SINGLE_CHOICE", 1, [["do-while", true], ["for", false]]],
        ]);
    const exceptions = seedAssessment(105, 1, "Exceptions Quiz", "PUBLISHED",
        { passingScore: 50, maxAttempts: 1, timeLimitMinutes: null }, "Checked and unchecked exceptions.", [
            ["IOException is a checked exception.", "TRUE_FALSE", 1, [["True", true], ["False", false]]],
        ]);
    const rest = seedAssessment(201, 2, "REST Basics", "PUBLISHED",
        { passingScore: 50, maxAttempts: 2, timeLimitMinutes: null }, "HTTP methods and status codes.", [
            ["Which method creates a resource?", "SINGLE_CHOICE", 1, [["POST", true], ["GET", false], ["DELETE", false]]],
        ]);
    const react = seedAssessment(301, 3, "React Quiz", "PUBLISHED",
        { passingScore: 50, maxAttempts: 2, timeLimitMinutes: null }, "Components and hooks.", [
            ["Hooks can be called inside loops.", "TRUE_FALSE", 1, [["True", false], ["False", true]]],
        ]);
    assessments = [java, oop, collections, old, exceptions, rest, react];
    attempts = [
        seedAttempt(collections, 7, 1, [true, false], "2026-11-28T14:00:00.000Z"),
        seedAttempt(exceptions, 7, 1, [true], "2026-11-29T15:00:00.000Z"),
        seedAttempt(java, 8, 1, [false, true], "2026-11-30T10:00:00.000Z"),
        seedAttempt(java, 8, 2, [true, true], "2026-12-01T10:00:00.000Z"),
    ];
    assessments.push(seedCodingQuiz());
}

const GREETING_STARTER = [
    "import java.util.Scanner;",
    "",
    "public class Main {",
    "    public static void main(String[] args) {",
    "        Scanner in = new Scanner(System.in);",
    "        // Read a name and print \"Hello, <name>\"",
    "    }",
    "}",
].join("\n");

/** 202 "Java Coding Practice" (course 2): one CODING question (1 sample + 2 hidden tests) and one choice question. */
function seedCodingQuiz(): StoredAssessment {
    const quiz = seedAssessment(202, 2, "Java Coding Practice", "PUBLISHED",
        { passingScore: 50, maxAttempts: 3, timeLimitMinutes: null }, "Write small Java programs.", [
            ["Greeting: read a name from the input and print \"Hello, <name>\".", "CODING", 5, []],
            ["Which Scanner method reads a whole line?", "SINGLE_CHOICE", 1, [["nextLine()", true], ["next()", false]]],
        ]);
    Object.assign(quiz.questions[0], {
        language: "JAVA", starterCode: GREETING_STARTER, testCases: [
            { input: "Ada", expectedOutput: "Hello, Ada", sample: true },
            { input: "Linus", expectedOutput: "Hello, Linus", sample: false },
            { input: "Grace", expectedOutput: "Hello, Grace", sample: false },
        ],
    });
    return quiz;
}

resetAssessmentMocks();

// ------------------------------------------------------------------ helpers

const copy = <T>(value: T): T => JSON.parse(JSON.stringify(value)) as T;
const nowIso = () => new Date().toISOString();

function totalPoints(assessment: StoredAssessment): number {
    return assessment.questions.reduce((sum, q) => sum + q.points, 0);
}

function isPastDue(assessment: StoredAssessment): boolean {
    return assessment.dueAt !== null && Date.now() >= new Date(assessment.dueAt).getTime();
}

function acceptsNewAttempts(assessment: StoredAssessment): boolean {
    return assessment.status === "PUBLISHED" && !isPastDue(assessment);
}

const visibleToLearners = (status: AssessmentStatus) => status === "PUBLISHED" || status === "CLOSED";

/** The security chain's role gate (403 ACCESS_DENIED), checked before anything else. */
function requireRole(user: CurrentUser, allowed: "MANAGER" | "LEARNER"): void {
    const ok = allowed === "LEARNER" ? user.role === "LEARNER" : user.role !== "LEARNER";
    if (!ok) throw new MockApiError(403, "ACCESS_DENIED", "You do not have permission to do this.");
}

function requireCourse(courseId: number) {
    const course = COURSES.find((c) => c.courseId === courseId);
    if (!course) throw new MockApiError(404, "COURSE_NOT_FOUND", `Course ${courseId} was not found.`);
    return course;
}

function requireCanManage(user: CurrentUser, courseId: number): void {
    const course = requireCourse(courseId);
    if (user.role !== "ADMIN" && !(user.role === "TRAINER" && course.trainerId === user.userId)) {
        throw new MockApiError(403, "NOT_COURSE_OWNER", "Only the course's trainer or an admin can do this.");
    }
}

function requireEnrolled(user: CurrentUser, courseId: number): void {
    if (!(ACTIVE_ENROLMENTS[user.userId] ?? []).includes(courseId)) {
        throw new MockApiError(403, "NOT_ENROLLED", "You must be enrolled in this course.");
    }
}

function findAssessment(id: number): StoredAssessment {
    const assessment = assessments.find((a) => a.id === id && a.active);
    if (!assessment) throw new MockApiError(404, "ASSESSMENT_NOT_FOUND", `Assessment ${id} was not found.`);
    return assessment;
}

function managedAssessment(user: CurrentUser, id: number): StoredAssessment {
    requireRole(user, "MANAGER");
    const assessment = findAssessment(id);
    requireCanManage(user, assessment.courseId);
    return assessment;
}

/** Learners: enrolled, and the quiz must be PUBLISHED or CLOSED (404 otherwise, so drafts stay hidden). */
function visibleAssessment(user: CurrentUser, id: number): StoredAssessment {
    const assessment = findAssessment(id);
    requireEnrolled(user, assessment.courseId);
    if (!visibleToLearners(assessment.status)) {
        throw new MockApiError(404, "ASSESSMENT_NOT_FOUND", `Assessment ${id} was not found.`);
    }
    return assessment;
}

function toResponse(assessment: StoredAssessment, showCorrect: boolean): Assessment {
    return copy({
        id: assessment.id, courseId: assessment.courseId, title: assessment.title,
        description: assessment.description, passingScore: assessment.passingScore,
        maxAttempts: assessment.maxAttempts, timeLimitMinutes: assessment.timeLimitMinutes,
        dueAt: assessment.dueAt, status: assessment.status, acceptingAttempts: acceptsNewAttempts(assessment),
        totalPoints: totalPoints(assessment), publishedAt: assessment.publishedAt,
        questions: assessment.questions.map((q) => toQuestionView(q, showCorrect)),
    });
}

function toQuestionView(q: StoredQuestion, showCorrect: boolean): QuestionView {
    const view: QuestionView = {
        id: q.id, prompt: q.prompt, type: q.type, points: q.points, position: q.position,
        // Learners get NO "correct" key at all (like the backend's NON_NULL).
        options: q.options.map((o) => (showCorrect
            ? { id: o.id, text: o.text, position: o.position, correct: o.correct }
            : { id: o.id, text: o.text, position: o.position })),
    };
    if (q.type !== "CODING") return view;
    const tests = q.testCases ?? [];
    view.language = q.language ?? undefined;
    view.starterCode = q.starterCode ?? null;
    if (showCorrect) {
        view.testCases = tests.map((t) => ({ input: t.input, expectedOutput: t.expectedOutput, sample: t.sample }));
    } else {
        // Learners: the samples only (no "sample" key), plus how MANY hidden tests - never which.
        view.sampleTests = tests.filter((t) => t.sample).map((t) => ({ input: t.input, expectedOutput: t.expectedOutput }));
        view.hiddenTestCount = tests.filter((t) => !t.sample).length;
    }
    return view;
}

function toSummary(assessment: StoredAssessment): AssessmentSummary {
    return {
        id: assessment.id, courseId: assessment.courseId, title: assessment.title, status: assessment.status,
        acceptingAttempts: acceptsNewAttempts(assessment), passingScore: assessment.passingScore,
        maxAttempts: assessment.maxAttempts, timeLimitMinutes: assessment.timeLimitMinutes,
        dueAt: assessment.dueAt, questionCount: assessment.questions.length,
        totalPoints: totalPoints(assessment), publishedAt: assessment.publishedAt,
    };
}

function outOfRange(value: number | null, range: { min: number; max: number }): boolean {
    return value !== null && (!Number.isInteger(value) || value < range.min || value > range.max);
}

function validateSettings(settings: UpdateSettingsRequest): void {
    const errors: FieldError[] = [];
    if (outOfRange(settings.maxAttempts, LIMITS.maxAttempts)) {
        errors.push({ field: "maxAttempts", message: "must be between 1 and 10" });
    }
    if (outOfRange(settings.timeLimitMinutes, LIMITS.timeLimitMinutes)) {
        errors.push({ field: "timeLimitMinutes", message: "must be between 1 and 600" });
    }
    if (errors.length) throw new MockApiError(400, "VALIDATION_FAILED", "The request has invalid fields.", errors);
    if (settings.dueAt !== null && new Date(settings.dueAt).getTime() <= Date.now()) {
        throw new MockApiError(400, "INVALID_SETTINGS", "The due date must be in the future.");
    }
}

function validateRequest(request: CreateAssessmentRequest): void {
    const errors: FieldError[] = [];
    if (!request.title?.trim()) errors.push({ field: "title", message: "must not be blank" });
    if (outOfRange(request.passingScore, LIMITS.passingScore)) {
        errors.push({ field: "passingScore", message: "must be between 0 and 100" });
    }
    if (!request.questions?.length) errors.push({ field: "questions", message: "must not be empty" });
    if (errors.length) throw new MockApiError(400, "VALIDATION_FAILED", "The request has invalid fields.", errors);

    validateSettings(request);
    request.questions.forEach((question, i) => {
        if (question.type === "CODING") {
            validateCodingQuestion(question, i + 1);
            return;
        }
        if ((question.testCases?.length ?? 0) > 0 || question.language || question.starterCode) {
            throw new MockApiError(400, "INVALID_QUESTION", `Question ${i + 1} is not a CODING question, so it can't have `
                + "test cases, a language or starter code.");
        }
        if (question.options.length < LIMITS.options.min || question.options.length > LIMITS.options.max) {
            throw new MockApiError(400, "INVALID_QUESTION",
                `Question ${i + 1} must have 2 to 6 options (found ${question.options.length}).`);
        }
        const correct = question.options.filter((o) => o.correct).length;
        if (correct !== 1) {
            throw new MockApiError(400, "INVALID_QUESTION",
                `Question ${i + 1} must have exactly one correct option (found ${correct}).`);
        }
        if (question.type === "TRUE_FALSE" && question.options.length !== 2) {
            throw new MockApiError(400, "INVALID_QUESTION", `Question ${i + 1} is TRUE_FALSE and needs exactly 2 options.`);
        }
    });
}

/** Same messages as the backend's AssessmentService.validateCodingQuestion. */
function validateCodingQuestion(question: QuestionRequest, n: number): void {
    const invalid = (message: string) => new MockApiError(400, "INVALID_QUESTION", message);
    if (question.options?.length) throw invalid(`Question ${n} is a CODING question and can't have options.`);
    if (!question.language) throw invalid(`Question ${n} is a CODING question and needs a language.`);
    const tests = question.testCases ?? [];
    if (tests.length === 0) throw invalid(`Question ${n} needs at least one test case.`);
    if (tests.length > LIMITS.testCasesMax) throw invalid(`Question ${n} can have at most 20 test cases.`);
    if (!tests.some((t) => t.sample)) throw invalid(`Question ${n} needs at least one sample test case that learners can see.`);
}

function applyRequest(assessment: StoredAssessment, request: CreateAssessmentRequest): void {
    assessment.title = request.title.trim();
    assessment.description = request.description?.trim() || null;
    assessment.passingScore = request.passingScore;
    assessment.maxAttempts = request.maxAttempts;
    assessment.timeLimitMinutes = request.timeLimitMinutes;
    assessment.dueAt = request.dueAt;
    assessment.questions = request.questions.map((q, i) => ({
        id: nextId++, prompt: q.prompt.trim(), type: q.type, points: q.points, position: i + 1,
        options: q.options.map((o, j) => ({ id: nextId++, text: o.text.trim(), correct: o.correct, position: j + 1 })),
        ...(q.type === "CODING" ? {
            language: q.language ?? null, starterCode: q.starterCode ?? null,
            testCases: (q.testCases ?? []).map((t) => ({ input: t.input, expectedOutput: t.expectedOutput, sample: t.sample })),
        } : {}),
    }));
}

// ------------------------------------------------------------------ code runner stand-in

/**
 * Mock mode can't run Java, so this only PRETENDS (the real runner is the backend's ProcessJavaCodeRunner):
 * unbalanced { } = compile error; code identical to the starter code = every test fails (prints nothing);
 * any other code = every test passes (prints the expected output). Enough to demo the screens.
 */
function mockRun(question: StoredQuestion, code: string, tests: TestCaseRequest[])
    : { compiled: boolean; compileError: string | null; outputs: string[] } {
    const opens = (code.match(/{/g) ?? []).length;
    const closes = (code.match(/}/g) ?? []).length;
    if (opens !== closes) {
        return { compiled: false, compileError: "Main.java: error: reached end of file while parsing", outputs: [] };
    }
    const untouched = code.trim() === (question.starterCode ?? "").trim();
    return { compiled: true, compileError: null, outputs: tests.map((t) => (untouched ? "" : t.expectedOutput)) };
}

const sameOutput = (expected: string, actual: string) =>
    expected.replace(/\r\n/g, "\n").replace(/[ \t]+$/gm, "").trimEnd()
    === actual.replace(/\r\n/g, "\n").replace(/[ \t]+$/gm, "").trimEnd();

function gradeCode(question: StoredQuestion, code: string)
    : { testsPassed: number; testsTotal: number; points: number } {
    const tests = question.testCases ?? [];
    const run = mockRun(question, code, tests);
    const testsPassed = run.compiled ? tests.filter((t, i) => sameOutput(t.expectedOutput, run.outputs[i])).length : 0;
    const testsTotal = tests.length;
    // points = question points * passed / total, rounded DOWN (like the backend's CodingGrader)
    return { testsPassed, testsTotal, points: Math.floor((question.points * testsPassed) / testsTotal) };
}

function isTimeUp(attempt: AttemptResult): boolean {
    return attempt.deadlineAt !== null && Date.now() > new Date(attempt.deadlineAt).getTime() + SUBMIT_GRACE_MS;
}

function findAttempt(attemptId: number): AttemptResult {
    const attempt = attempts.find((a) => a.attemptId === attemptId);
    if (!attempt) throw new MockApiError(404, "ATTEMPT_NOT_FOUND", `Attempt ${attemptId} was not found.`);
    return attempt;
}

function notOwner(): MockApiError {
    return new MockApiError(403, "NOT_ATTEMPT_OWNER", "This attempt belongs to another learner.");
}

// ------------------------------------------------------------------ assessments (AssessmentService)

export function mockListForCourse(user: CurrentUser, courseId: number): AssessmentSummary[] {
    requireCourse(courseId);
    if (user.role === "LEARNER") {
        requireEnrolled(user, courseId);
    } else {
        requireCanManage(user, courseId);
    }
    return assessments
        .filter((a) => a.courseId === courseId && a.active)
        .filter((a) => user.role !== "LEARNER" || visibleToLearners(a.status))
        .sort((a, b) => a.id - b.id)
        .map(toSummary);
}

export function mockGetAssessment(user: CurrentUser, id: number): Assessment {
    if (user.role === "LEARNER") {
        return toResponse(visibleAssessment(user, id), false);
    }
    const assessment = findAssessment(id);
    requireCanManage(user, assessment.courseId);
    return toResponse(assessment, true);
}

export function mockCreateAssessment(user: CurrentUser, courseId: number, request: CreateAssessmentRequest): Assessment {
    requireRole(user, "MANAGER");
    requireCanManage(user, courseId);
    validateRequest(request);
    const assessment: StoredAssessment = {
        id: nextId++, courseId, title: "", description: null, passingScore: 0, maxAttempts: 1,
        timeLimitMinutes: null, dueAt: null, status: "DRAFT", active: true, publishedAt: null, questions: [],
    };
    applyRequest(assessment, request);
    assessments.push(assessment);
    return toResponse(assessment, true);
}

export function mockUpdateDraft(user: CurrentUser, id: number, request: CreateAssessmentRequest): Assessment {
    const assessment = managedAssessment(user, id);
    if (assessment.status !== "DRAFT") {
        throw new MockApiError(409, "ASSESSMENT_NOT_EDITABLE",
            `Only DRAFT assessments can be edited (this one is ${assessment.status}).`);
    }
    validateRequest(request);
    applyRequest(assessment, request);
    return toResponse(assessment, true);
}

export function mockUpdateSettings(user: CurrentUser, id: number, settings: UpdateSettingsRequest): Assessment {
    const assessment = managedAssessment(user, id);
    if (assessment.status === "ARCHIVED") {
        throw new MockApiError(409, "ASSESSMENT_NOT_EDITABLE", "ARCHIVED assessments cannot be changed.");
    }
    validateSettings(settings);
    assessment.maxAttempts = settings.maxAttempts;
    assessment.timeLimitMinutes = settings.timeLimitMinutes;
    assessment.dueAt = settings.dueAt;
    return toResponse(assessment, true);
}

const TRANSITIONS: Record<LifecycleAction, { from: AssessmentStatus[]; to: AssessmentStatus }> = {
    publish: { from: ["DRAFT"], to: "PUBLISHED" },
    close: { from: ["PUBLISHED"], to: "CLOSED" },
    reopen: { from: ["CLOSED"], to: "PUBLISHED" },
    archive: { from: ["PUBLISHED", "CLOSED"], to: "ARCHIVED" },
};

export function mockChangeStatus(user: CurrentUser, id: number, action: LifecycleAction): Assessment {
    const assessment = managedAssessment(user, id);
    const transition = TRANSITIONS[action];
    if (!transition.from.includes(assessment.status)) {
        throw new MockApiError(409, "INVALID_STATUS_TRANSITION",
            `Cannot ${action} an assessment that is ${assessment.status}.`);
    }
    if ((action === "publish" || action === "reopen") && isPastDue(assessment)) {
        throw new MockApiError(409, "INVALID_STATUS_TRANSITION", "The due date has passed. Change it first.");
    }
    if (action === "publish" && assessment.questions.length === 0) {
        throw new MockApiError(409, "INVALID_STATUS_TRANSITION", "Add at least one question before publishing.");
    }
    assessment.status = transition.to;
    if (action === "publish") assessment.publishedAt = nowIso();
    return toResponse(assessment, true);
}

export function mockDeleteAssessment(user: CurrentUser, id: number): void {
    managedAssessment(user, id).active = false;
}

// ------------------------------------------------------------------ attempts (AttemptService)

export function mockStartAttempt(user: CurrentUser, id: number): AttemptStart {
    requireRole(user, "LEARNER");
    const assessment = visibleAssessment(user, id);
    const start = (attempt: AttemptResult, resumed: boolean): AttemptStart => copy({
        attemptId: attempt.attemptId, assessmentId: id, attemptNumber: attempt.attemptNumber,
        maxAttempts: assessment.maxAttempts, startedAt: attempt.startedAt, deadlineAt: attempt.deadlineAt,
        resumed, assessment: toResponse(assessment, false),
    });

    const open = attempts.find((a) => a.assessmentId === id && a.userId === user.userId && a.status === "IN_PROGRESS");
    if (open) {
        if (!isTimeUp(open)) return start(open, true);
        open.status = "EXPIRED";
    }
    if (!acceptsNewAttempts(assessment)) {
        throw new MockApiError(409, "ASSESSMENT_NOT_ACCEPTING_ATTEMPTS", isPastDue(assessment)
            ? "The due date for this assessment has passed."
            : `This assessment is ${assessment.status} and does not accept new attempts.`);
    }
    const used = attempts.filter((a) => a.assessmentId === id && a.userId === user.userId).length;
    if (used >= assessment.maxAttempts) {
        throw new MockApiError(409, "MAX_ATTEMPTS_REACHED",
            `You have used all ${assessment.maxAttempts} attempt(s) for this assessment.`);
    }
    const now = Date.now();
    const attempt: AttemptResult = {
        attemptId: nextId++, assessmentId: id, userId: user.userId, attemptNumber: used + 1, status: "IN_PROGRESS",
        startedAt: new Date(now).toISOString(),
        deadlineAt: assessment.timeLimitMinutes === null ? null
            : new Date(now + assessment.timeLimitMinutes * 60_000).toISOString(),
        submittedAt: null, score: null, earnedPoints: null, totalPoints: null,
        passingScore: assessment.passingScore, passed: null, answers: [],
    };
    attempts.push(attempt);
    return start(attempt, false);
}

/** Learner -> attempt exists -> theirs -> IN_PROGRESS -> not past deadline + grace (else EXPIRED). */
function ownOpenAttempt(user: CurrentUser, attemptId: number): AttemptResult {
    requireRole(user, "LEARNER");
    const attempt = findAttempt(attemptId);
    if (attempt.userId !== user.userId) throw notOwner();
    if (attempt.status !== "IN_PROGRESS") {
        throw new MockApiError(409, "ATTEMPT_NOT_IN_PROGRESS", `This attempt is already ${attempt.status}.`);
    }
    if (isTimeUp(attempt)) {
        attempt.status = "EXPIRED";   // still counts as used
        throw new MockApiError(409, "ATTEMPT_TIME_EXPIRED", "The time limit for this attempt has passed.");
    }
    return attempt;
}

/** CODING question: run the code against its SAMPLE tests only. Nothing is saved. */
export function mockRunSamples(user: CurrentUser, attemptId: number, questionId: number, request: RunCodeRequest)
    : RunSamplesResponse {
    const attempt = ownOpenAttempt(user, attemptId);
    const assessment = assessments.find((a) => a.id === attempt.assessmentId)!;
    const question = assessment.questions.find((q) => q.id === questionId);
    if (!question) {
        throw new MockApiError(400, "INVALID_ANSWER", `Question ${questionId} is not part of this assessment.`);
    }
    if (question.type !== "CODING") {
        throw new MockApiError(400, "INVALID_ANSWER", `Question ${questionId} is not a coding question.`);
    }
    const samples = (question.testCases ?? []).filter((t) => t.sample);
    const run = mockRun(question, request.code, samples);
    if (!run.compiled) return { compiled: false, compileError: run.compileError, results: [] };
    return {
        compiled: true, compileError: null,
        results: samples.map((t, i) => ({
            number: i + 1, input: t.input, expectedOutput: t.expectedOutput, actualOutput: run.outputs[i],
            passed: sameOutput(t.expectedOutput, run.outputs[i]), outcome: "OK" as const,
        })),
    };
}

export function mockSubmitAttempt(user: CurrentUser, attemptId: number, request: SubmitAttemptRequest): AttemptResult {
    const attempt = ownOpenAttempt(user, attemptId);

    const assessment = assessments.find((a) => a.id === attempt.assessmentId)!;
    const seen = new Set<number>();
    const graded: AnswerResult[] = request.answers.map((answer) => {
        const question = assessment.questions.find((q) => q.id === answer.questionId);
        if (!question) {
            throw new MockApiError(400, "INVALID_ANSWER", `Question ${answer.questionId} is not part of this assessment.`);
        }
        if (seen.has(question.id)) {
            throw new MockApiError(400, "INVALID_ANSWER", `Question ${question.id} was answered more than once.`);
        }
        seen.add(question.id);
        if (question.type === "CODING") {
            if (answer.selectedOptionId != null || !answer.code?.trim()) {
                throw new MockApiError(400, "INVALID_ANSWER",
                    `Question ${question.id} is a coding question: send code, not an option.`);
            }
            const graded = gradeCode(question, answer.code);
            return { questionId: question.id, selectedOptionId: null, correct: graded.testsPassed === graded.testsTotal,
                pointsAwarded: graded.points, code: answer.code, testsPassed: graded.testsPassed,
                testsTotal: graded.testsTotal };
        }
        if (answer.code !== undefined && answer.code !== null) {
            throw new MockApiError(400, "INVALID_ANSWER", `Question ${question.id} needs a selected option.`);
        }
        const option = question.options.find((o) => o.id === answer.selectedOptionId);
        if (!option) {
            throw new MockApiError(400, "INVALID_ANSWER",
                `Option ${answer.selectedOptionId} does not belong to question ${question.id}.`);
        }
        return { questionId: question.id, selectedOptionId: option.id, correct: option.correct,
            pointsAwarded: option.correct ? question.points : 0 };
    });

    const earned = graded.reduce((sum, a) => sum + a.pointsAwarded, 0);
    const total = totalPoints(assessment);
    const score = Math.floor((earned * 100) / total);   // rounded DOWN, like GradingCalculator
    Object.assign(attempt, {
        status: "SUBMITTED", submittedAt: nowIso(), answers: graded, earnedPoints: earned, totalPoints: total,
        score, passed: score >= assessment.passingScore,
    });
    return copy(attempt);
}

export function mockMyAttempts(user: CurrentUser, id: number): AttemptResult[] {
    requireRole(user, "LEARNER");
    visibleAssessment(user, id);
    return copy(attempts
        .filter((a) => a.assessmentId === id && a.userId === user.userId)
        .sort((a, b) => a.attemptNumber - b.attemptNumber));
}

export function mockGetAttempt(user: CurrentUser, attemptId: number): AttemptResult {
    const attempt = findAttempt(attemptId);
    if (user.role === "LEARNER") {
        if (attempt.userId !== user.userId) throw notOwner();
    } else {
        const assessment = assessments.find((a) => a.id === attempt.assessmentId)!;
        requireCanManage(user, assessment.courseId);
    }
    return copy(attempt);
}

export function mockAssessmentAttempts(user: CurrentUser, id: number, page: number, size: number)
    : PageResponse<AttemptResult> {
    managedAssessment(user, id);
    const all = attempts
        .filter((a) => a.assessmentId === id)
        .sort((a, b) => (b.submittedAt ?? "").localeCompare(a.submittedAt ?? ""));
    return copy({
        content: all.slice(page * size, page * size + size),
        page,
        size,
        totalElements: all.length,
        totalPages: Math.ceil(all.length / size),
    });
}
