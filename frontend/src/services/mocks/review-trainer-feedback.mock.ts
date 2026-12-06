// Mock-mode backup of private Trainer Feedback (NEXT_PUBLIC_USE_MOCKS=true): same rules, error codes and demo
// rows as the backend + DOCS/m5-demo/m5-demo-seed.sql (ids 9300-9399). Who is calling comes from the View-as
// toggle (getMockViewer). State lives in sessionStorage so it survives page changes and role switches.

import { getMockViewer, MOCK_COURSES, MOCK_ENROLMENTS, MockApiError } from "@/services/mocks/reviews.mock";
import type { RoleName } from "@/types/auth";
import type {
    AdminFeedbackRequest,
    CategoryAverages,
    FeedbackRequestCreate,
    FeedbackSubmission,
    FeedbackThanks,
    FeedbackTrend,
    InsightFilters,
    LearnerFeedbackRequest,
    TeachingFeedback,
    TrainerFeedbackCourse,
    TrainerInsight,
    TrainerInsightDetail,
} from "@/types/review-trainer-feedback";
import {
    FEEDBACK_THANKS,
    MAX_FEEDBACK_COMMENT_LENGTH,
    MAX_REQUEST_MESSAGE_LENGTH,
    MIN_RESPONSES_FOR_RESULTS,
    NEEDS_ATTENTION_BELOW,
} from "@/types/review-trainer-feedback";

interface MockRequest {
    requestId: number;
    courseId: number;
    trainerId: number;
    status: "OPEN" | "CLOSED";
    message: string | null;
    opensAt: string;
    closesAt: string | null;
    closedAt: string | null;
    createdAt: string;
}

interface MockAnswer extends Omit<FeedbackSubmission, "overall"> {
    responseId: number;
    requestId: number;
    learnerId: number;
    overall: number;
    createdAt: string;
}

interface TfState {
    nextId: number;
    requests: MockRequest[];
    answers: MockAnswer[];
}

/** Full names + e-mails for the admin views (same users as the seed). */
const PEOPLE: Record<number, { name: string; email: string }> = {
    9002: { name: "Tara Trainer", email: "tara.trainer@m5.demo" },
    9003: { name: "Omar Okafor", email: "omar.trainer@m5.demo" },
    9004: { name: "Leo Learner", email: "leo.learner@m5.demo" },
    9005: { name: "Mia Moreno", email: "mia.learner@m5.demo" },
    9006: { name: "Noah Nguyen", email: "noah.learner@m5.demo" },
    9007: { name: "Pia Patel", email: "pia.learner@m5.demo" },
    9008: { name: "Raj Rao", email: "raj.learner@m5.demo" },
};

/** The two extra demo learners' enrolments (seed 9208-9210); the rest come from the reviews mock. */
const EXTRA_ENROLMENTS = [
    { userId: 9007, courseId: 9101, status: "ACTIVE" },
    { userId: 9008, courseId: 9101, status: "COMPLETED" },
    { userId: 9008, courseId: 9103, status: "ACTIVE" },
];

export const TF_MOCK_STORAGE_KEY = "m5-trainer-feedback-mock";

function answer(responseId: number, requestId: number, learnerId: number, ratings: number[], comment: string | null,
                createdAt: string): MockAnswer {
    const [overall, clarity, pace, helpfulness, engagement] = ratings;
    return { responseId, requestId, learnerId, overall, clarity, pace, helpfulness, engagement, comment, createdAt };
}

function seed(): TfState {
    return {
        nextId: 9370,
        requests: [
            { requestId: 9301, courseId: 9101, trainerId: 9002, status: "CLOSED", message: "How was the first half of Java Fundamentals?",
                opensAt: "2026-11-01T09:00:00Z", closesAt: "2026-11-15T17:00:00Z", closedAt: "2026-11-15T17:00:00Z",
                createdAt: "2026-11-01T09:00:00Z" },
            { requestId: 9302, courseId: 9101, trainerId: 9002, status: "OPEN", message: "Second half: tell me what to improve.",
                opensAt: "2026-12-01T09:00:00Z", closesAt: null, closedAt: null, createdAt: "2026-12-01T09:00:00Z" },
            { requestId: 9303, courseId: 9103, trainerId: 9003, status: "CLOSED", message: null,
                opensAt: "2026-11-10T09:00:00Z", closesAt: null, closedAt: "2026-11-24T17:00:00Z", createdAt: "2026-11-10T09:00:00Z" },
        ],
        answers: [
            answer(9351, 9301, 9005, [5, 5, 4, 5, 5], "Very clear explanations and great live coding.", "2026-11-03T18:00:00Z"),
            answer(9352, 9301, 9006, [4, 4, 3, 4, 4], "Good, but the pace on generics was a bit fast.", "2026-11-05T18:00:00Z"),
            answer(9353, 9301, 9007, [4, 4, 4, 5, 3], null, "2026-11-08T18:00:00Z"),
            answer(9354, 9301, 9008, [4, 5, 4, 4, 4], "Always answers questions patiently.", "2026-11-12T18:00:00Z"),
            answer(9361, 9303, 9004, [3, 2, 2, 3, 3], "Hard to follow when the examples skip steps.", "2026-11-12T18:00:00Z"),
            answer(9362, 9303, 9005, [2, 2, 1, 3, 2], "Too fast, and questions in chat were ignored.", "2026-11-14T18:00:00Z"),
            answer(9363, 9303, 9008, [3, 3, 2, 3, 3], null, "2026-11-20T18:00:00Z"),
        ],
    };
}

function storage(): Storage | null {
    try {
        return typeof window === "undefined" ? null : window.sessionStorage;
    } catch {
        return null;
    }
}

function load(): TfState {
    try {
        const saved = storage()?.getItem(TF_MOCK_STORAGE_KEY);
        if (saved) return JSON.parse(saved) as TfState;
    } catch {
        // broken or blocked storage: start from the seed
    }
    return seed();
}

let state: TfState = load();

function save(): void {
    try {
        storage()?.setItem(TF_MOCK_STORAGE_KEY, JSON.stringify(state));
    } catch {
        // full or blocked storage: the in-memory state still works for this page
    }
}

/** Back to the seed rows ("Reset demo data" and tests). */
export function resetTrainerFeedbackMocks(): void {
    state = seed();
    try {
        storage()?.removeItem(TF_MOCK_STORAGE_KEY);
    } catch {
        // ignore
    }
}

/** Re-read sessionStorage (what a page reload does). */
export function reloadTrainerFeedbackMocksFromStorage(): void {
    state = load();
}

// ---------- helpers (same rules as the backend services) ----------

const now = () => new Date().toISOString();

function requireRole(role: RoleName): number {
    const viewer = getMockViewer();
    if (viewer.role !== role) throw new MockApiError(403, "ACCESS_DENIED", "Your role is not allowed to do this.");
    return viewer.userId;
}

function isOpen(r: MockRequest): boolean {
    return r.status === "OPEN" && (r.closesAt === null || new Date(r.closesAt).getTime() > Date.now());
}

function effectiveClosedAt(r: MockRequest): string | null {
    return r.closedAt ?? (isOpen(r) ? null : r.closesAt);
}

function courseName(courseId: number): string {
    return MOCK_COURSES.find((c) => c.courseId === courseId)?.courseName ?? `Course ${courseId}`;
}

function enrolledCourseIds(userId: number): number[] {
    return [...MOCK_ENROLMENTS, ...EXTRA_ENROLMENTS]
        .filter((e) => e.userId === userId && (e.status === "ACTIVE" || e.status === "COMPLETED"))
        .map((e) => e.courseId);
}

function findRequest(requestId: number): MockRequest {
    const found = state.requests.find((r) => r.requestId === requestId);
    if (!found) throw new MockApiError(404, "FEEDBACK_REQUEST_NOT_FOUND", `Feedback request ${requestId} was not found`);
    return found;
}

function answersOf(requestId: number): MockAnswer[] {
    return state.answers.filter((a) => a.requestId === requestId).sort((a, b) => a.createdAt.localeCompare(b.createdAt));
}

const round = (value: number) => Math.round(value * 10) / 10;

function rawAverage(values: (number | null)[]): number | null {
    const answered = values.filter((v): v is number => v !== null);
    return answered.length === 0 ? null : answered.reduce((sum, v) => sum + v, 0) / answered.length;
}

function averages(list: MockAnswer[]): CategoryAverages {
    const avg = (pick: (a: MockAnswer) => number | null) => {
        const value = rawAverage(list.map(pick));
        return value === null ? null : round(value);
    };
    return {
        overall: avg((a) => a.overall), clarity: avg((a) => a.clarity), pace: avg((a) => a.pace),
        helpfulness: avg((a) => a.helpfulness), engagement: avg((a) => a.engagement),
    };
}

const newestFirst = (a: MockRequest, b: MockRequest) => b.createdAt.localeCompare(a.createdAt) || b.requestId - a.requestId;

/** Trainer view: anonymous, results only from MIN_RESPONSES_FOR_RESULTS answers. */
function toTeaching(r: MockRequest): TeachingFeedback {
    const list = answersOf(r.requestId);
    const available = list.length >= MIN_RESPONSES_FOR_RESULTS;
    return {
        requestId: r.requestId, courseId: r.courseId, courseName: courseName(r.courseId), status: isOpen(r) ? "OPEN" : "CLOSED",
        message: r.message, opensAt: r.opensAt, closesAt: r.closesAt, closedAt: effectiveClosedAt(r),
        responseCount: list.length, minimumResponses: MIN_RESPONSES_FOR_RESULTS, resultsAvailable: available,
        averages: available ? averages(list) : null,
        comments: available ? list.map((a) => a.comment?.trim() ?? "").filter(Boolean).sort() : [],
    };
}

function ownRequest(requestId: number, trainerId: number): MockRequest {
    const r = findRequest(requestId);
    if (r.trainerId !== trainerId) throw new MockApiError(403, "NOT_REQUEST_OWNER", "You can only see your own feedback requests");
    return r;
}

// ---------- trainer ----------

export function mockTrainerFeedbackCourses(): TrainerFeedbackCourse[] {
    const me = requireRole("TRAINER");
    return MOCK_COURSES.filter((c) => c.trainerId === me)
        .sort((a, b) => a.courseName.localeCompare(b.courseName))
        .map((c) => {
            const open = state.requests.find((r) => r.courseId === c.courseId && isOpen(r));
            return { courseId: c.courseId, courseName: c.courseName, openRequestId: open?.requestId ?? null,
                openRequestClosesAt: open?.closesAt ?? null };
        });
}

export function mockMyTeachingFeedback(): TeachingFeedback[] {
    const me = requireRole("TRAINER");
    return state.requests.filter((r) => r.trainerId === me).sort(newestFirst).map(toTeaching);
}

export function mockRequestTeachingFeedback(body: FeedbackRequestCreate): TeachingFeedback {
    const me = requireRole("TRAINER");
    const message = body.message?.trim() || null;
    if (message && message.length > MAX_REQUEST_MESSAGE_LENGTH) {
        throw new MockApiError(400, "VALIDATION_FAILED", "Message must be 500 characters or fewer");
    }
    const course = MOCK_COURSES.find((c) => c.courseId === body.courseId);
    if (!course) throw new MockApiError(404, "COURSE_NOT_FOUND", `Course ${body.courseId} was not found`);
    if (course.trainerId !== me) {
        throw new MockApiError(403, "NOT_COURSE_TRAINER", "You can only request feedback for your own courses");
    }
    if (body.closesAt && new Date(body.closesAt).getTime() <= Date.now()) {
        throw new MockApiError(400, "INVALID_CLOSE_DATE", "The close date must be in the future.");
    }
    for (const r of state.requests.filter((x) => x.courseId === course.courseId && x.status === "OPEN")) {
        if (isOpen(r)) throw new MockApiError(409, "FEEDBACK_REQUEST_ALREADY_OPEN", "This course already has an open feedback request.");
        r.status = "CLOSED";
        r.closedAt = r.closesAt;
    }
    const created: MockRequest = {
        requestId: state.nextId++, courseId: course.courseId, trainerId: me, status: "OPEN", message,
        opensAt: now(), closesAt: body.closesAt ?? null, closedAt: null, createdAt: now(),
    };
    state.requests.push(created);
    save();
    return toTeaching(created);
}

export function mockCloseFeedbackRequest(requestId: number): TeachingFeedback {
    const r = ownRequest(requestId, requireRole("TRAINER"));
    if (!isOpen(r)) throw new MockApiError(409, "FEEDBACK_REQUEST_CLOSED", "This feedback request is closed.");
    r.status = "CLOSED";
    r.closedAt = now();
    save();
    return toTeaching(r);
}

export function mockTeachingFeedbackResults(requestId: number): TeachingFeedback {
    return toTeaching(ownRequest(requestId, requireRole("TRAINER")));
}

// ---------- learner ----------

export function mockMyFeedbackRequests(): LearnerFeedbackRequest[] {
    const me = requireRole("LEARNER");
    const courses = enrolledCourseIds(me);
    return state.requests.filter((r) => courses.includes(r.courseId) && isOpen(r)).sort(newestFirst).map((r) => {
        const trainer = PEOPLE[r.trainerId]?.name.split(" ") ?? ["Trainer"];
        return {
            requestId: r.requestId, courseId: r.courseId, courseName: courseName(r.courseId),
            trainerName: trainer.length > 1 ? `${trainer[0]} ${trainer[1].charAt(0)}.` : trainer[0],
            message: r.message, closesAt: r.closesAt,
            answered: state.answers.some((a) => a.requestId === r.requestId && a.learnerId === me),
        };
    });
}

export function mockSubmitTeachingFeedback(requestId: number, body: FeedbackSubmission): FeedbackThanks {
    const me = requireRole("LEARNER");
    const r = findRequest(requestId);
    if (!enrolledCourseIds(me).includes(r.courseId)) {
        throw new MockApiError(403, "NOT_ENROLLED_IN_COURSE", "Only learners of this course can answer this request");
    }
    if (!isOpen(r)) throw new MockApiError(409, "FEEDBACK_REQUEST_CLOSED", "This feedback request is closed.");
    const ratings = [body.overall, body.clarity, body.pace, body.helpfulness, body.engagement];
    if (!body.overall || ratings.some((v) => v !== null && (!Number.isInteger(v) || v < 1 || v > 5))) {
        throw new MockApiError(400, "INVALID_RATING", "Ratings are 1 to 5.");
    }
    const comment = body.comment?.trim() || null;
    if (comment && comment.length > MAX_FEEDBACK_COMMENT_LENGTH) {
        throw new MockApiError(400, "COMMENT_TOO_LONG", "Comment must be 1000 characters or fewer.");
    }
    if (state.answers.some((a) => a.requestId === requestId && a.learnerId === me)) {
        throw new MockApiError(409, "DUPLICATE_FEEDBACK", "You have already answered this feedback request.");
    }
    state.answers.push({ ...body, comment, responseId: state.nextId++, requestId, learnerId: me, createdAt: now() });
    save();
    return { requestId, courseName: courseName(r.courseId), message: FEEDBACK_THANKS };
}

// ---------- admin (read-only) ----------

function filtered(filters: InsightFilters): MockRequest[] {
    if (filters.from && filters.to && filters.from > filters.to) {
        throw new MockApiError(400, "INVALID_DATE_RANGE", "'from' must be on or before 'to'.");
    }
    return state.requests.filter((r) => (!filters.courseId || r.courseId === filters.courseId)
        && (!filters.from || r.createdAt.slice(0, 10) >= filters.from)
        && (!filters.to || r.createdAt.slice(0, 10) <= filters.to)).sort(newestFirst);
}

function insightRow(trainerId: number, requests: MockRequest[]): TrainerInsight {
    const all = requests.flatMap((r) => answersOf(r.requestId));
    const avg = averages(all);
    const perRequest = requests.map((r) => rawAverage(answersOf(r.requestId).map((a) => a.overall)))
        .filter((v): v is number => v !== null);
    let trend: FeedbackTrend = "NONE";
    let trendDelta: number | null = null;
    if (perRequest.length >= 2) {
        trendDelta = round(perRequest[0] - perRequest[1]);
        trend = trendDelta > 0 ? "UP" : trendDelta < 0 ? "DOWN" : "SAME";
    }
    return {
        trainerId, trainerName: PEOPLE[trainerId]?.name ?? `Trainer #${trainerId}`,
        courseCount: MOCK_COURSES.filter((c) => c.trainerId === trainerId).length,
        requestCount: requests.length, responseCount: all.length, averages: avg,
        lastRequestAt: requests[0]?.createdAt ?? null, trend, trendDelta,
        needsAttention: all.length >= MIN_RESPONSES_FOR_RESULTS && avg.overall !== null && avg.overall < NEEDS_ATTENTION_BELOW,
    };
}

export function mockTrainerInsights(filters: InsightFilters): TrainerInsight[] {
    requireRole("ADMIN");
    const matching = filtered(filters);
    const trainerIds = new Set<number>([
        ...MOCK_COURSES.filter((c) => !filters.courseId || c.courseId === filters.courseId).map((c) => c.trainerId),
        ...matching.map((r) => r.trainerId),
    ]);
    return [...trainerIds]
        .map((id) => insightRow(id, matching.filter((r) => r.trainerId === id)))
        .filter((row) => !filters.flaggedOnly || row.needsAttention)
        .sort((a, b) => Number(b.needsAttention) - Number(a.needsAttention) || a.trainerName.localeCompare(b.trainerName));
}

export function mockTrainerInsightDetail(trainerId: number, filters: InsightFilters): TrainerInsightDetail {
    requireRole("ADMIN");
    const known = PEOPLE[trainerId] !== undefined || MOCK_COURSES.some((c) => c.trainerId === trainerId);
    if (!known) throw new MockApiError(404, "TRAINER_NOT_FOUND", `Trainer ${trainerId} was not found`);
    const theirs = filtered(filters).filter((r) => r.trainerId === trainerId);
    const requests: AdminFeedbackRequest[] = theirs.map((r) => {
        const list = answersOf(r.requestId);
        return {
            requestId: r.requestId, courseId: r.courseId, courseName: courseName(r.courseId), status: isOpen(r) ? "OPEN" : "CLOSED",
            message: r.message, opensAt: r.opensAt, closesAt: r.closesAt, closedAt: effectiveClosedAt(r), createdAt: r.createdAt,
            responseCount: list.length, averages: averages(list),
            responses: list.map((a) => ({
                responseId: a.responseId, learnerId: a.learnerId,
                learnerName: PEOPLE[a.learnerId]?.name ?? `Learner #${a.learnerId}`,
                learnerEmail: PEOPLE[a.learnerId]?.email ?? null,
                overall: a.overall, clarity: a.clarity, pace: a.pace, helpfulness: a.helpfulness, engagement: a.engagement,
                comment: a.comment, createdAt: a.createdAt,
            })),
        };
    });
    return { trainer: insightRow(trainerId, theirs), requests };
}
