import { beforeEach, describe, expect, test } from "@jest/globals";

import { DEMO_VIEWERS, MockApiError, setMockViewer } from "@/services/mocks/reviews.mock";
import * as tf from "@/services/mocks/review-trainer-feedback.mock";
import type { MockApiError as MockApiErrorType } from "@/services/mocks/reviews.mock";

/** Mock mode follows the backend rules and error codes, with the same demo data as m5-demo-seed.sql. */

function codeOf(call: () => unknown): string | null {
    try {
        call();
        return null;
    } catch (error) {
        expect(error).toBeInstanceOf(MockApiError);
        return (error as MockApiErrorType).code;
    }
}

const OMAR = { userId: 9003, role: "TRAINER" as const, name: "Omar Okafor" };

beforeEach(() => {
    window.sessionStorage.clear();
    tf.resetTrainerFeedbackMocks();
});

describe("trainer", () => {
    beforeEach(() => setMockViewer(DEMO_VIEWERS.TRAINER));

    test("sees own courses with the open request and own requests with anonymous results", () => {
        expect(tf.mockTrainerFeedbackCourses()).toEqual([
            { courseId: 9101, courseName: "Java Fundamentals", openRequestId: 9302, openRequestClosesAt: null },
            { courseId: 9102, courseName: "Spring Boot APIs", openRequestId: null, openRequestClosesAt: null },
        ]);
        const [open, closed] = tf.mockMyTeachingFeedback();
        expect(open.requestId).toBe(9302);
        expect(open.resultsAvailable).toBe(false);
        expect(open.averages).toBeNull();
        expect(closed.responseCount).toBe(4);
        expect(closed.averages?.overall).toBe(4.3);
        expect(closed.comments).toEqual([
            "Always answers questions patiently.",
            "Good, but the pace on generics was a bit fast.",
            "Very clear explanations and great live coding.",
        ]);
        expect(JSON.stringify(closed)).not.toMatch(/learner|Mia|Noah|9005/i);
    });

    test("requests feedback once per course, closes early, and can ask again", () => {
        expect(codeOf(() => tf.mockRequestTeachingFeedback({ courseId: 9101 }))).toBe("FEEDBACK_REQUEST_ALREADY_OPEN");
        expect(codeOf(() => tf.mockRequestTeachingFeedback({ courseId: 9103 }))).toBe("NOT_COURSE_TRAINER");
        expect(codeOf(() => tf.mockRequestTeachingFeedback({ courseId: 1 }))).toBe("COURSE_NOT_FOUND");
        expect(codeOf(() => tf.mockRequestTeachingFeedback({ courseId: 9102, closesAt: "2000-01-01T00:00:00Z" })))
            .toBe("INVALID_CLOSE_DATE");
        expect(codeOf(() => tf.mockRequestTeachingFeedback({ courseId: 9102, message: "x".repeat(501) }))).toBe("VALIDATION_FAILED");

        const created = tf.mockRequestTeachingFeedback({ courseId: 9102, message: "  Week 3?  " });
        expect(created).toMatchObject({ courseId: 9102, status: "OPEN", message: "Week 3?", responseCount: 0, minimumResponses: 3 });

        const closed = tf.mockCloseFeedbackRequest(9302);
        expect(closed.status).toBe("CLOSED");
        expect(closed.closedAt).not.toBeNull();
        expect(codeOf(() => tf.mockCloseFeedbackRequest(9302))).toBe("FEEDBACK_REQUEST_CLOSED");
        expect(tf.mockRequestTeachingFeedback({ courseId: 9101 }).status).toBe("OPEN");
    });

    test("never sees another trainer's request", () => {
        expect(codeOf(() => tf.mockTeachingFeedbackResults(9303))).toBe("NOT_REQUEST_OWNER");
        expect(codeOf(() => tf.mockCloseFeedbackRequest(9303))).toBe("NOT_REQUEST_OWNER");
        expect(codeOf(() => tf.mockTeachingFeedbackResults(1))).toBe("FEEDBACK_REQUEST_NOT_FOUND");
        expect(tf.mockTeachingFeedbackResults(9301).responseCount).toBe(4);
    });

    test("cannot answer or read insights", () => {
        expect(codeOf(() => tf.mockMyFeedbackRequests())).toBe("ACCESS_DENIED");
        expect(codeOf(() => tf.mockTrainerInsights({}))).toBe("ACCESS_DENIED");
    });
});

describe("learner", () => {
    beforeEach(() => setMockViewer(DEMO_VIEWERS.LEARNER));

    test("sees the open request of an enrolled course and answers it once", () => {
        expect(tf.mockMyFeedbackRequests()).toEqual([{
            requestId: 9302, courseId: 9101, courseName: "Java Fundamentals", trainerName: "Tara T.",
            message: "Second half: tell me what to improve.", closesAt: null, answered: false,
        }]);
        expect(codeOf(() => tf.mockSubmitTeachingFeedback(9302, {
            overall: 0, clarity: null, pace: null, helpfulness: null, engagement: null, comment: null,
        }))).toBe("INVALID_RATING");
        expect(codeOf(() => tf.mockSubmitTeachingFeedback(9302, {
            overall: 4, clarity: null, pace: null, helpfulness: null, engagement: null, comment: "x".repeat(1001),
        }))).toBe("COMMENT_TOO_LONG");

        const thanks = tf.mockSubmitTeachingFeedback(9302, {
            overall: 4, clarity: 5, pace: null, helpfulness: 4, engagement: 3, comment: "  Nice  ",
        });
        expect(thanks).toEqual({ requestId: 9302, courseName: "Java Fundamentals", message: "Thanks, your feedback is anonymous to your trainer." });
        expect(tf.mockMyFeedbackRequests()[0].answered).toBe(true);
        expect(codeOf(() => tf.mockSubmitTeachingFeedback(9302, {
            overall: 4, clarity: null, pace: null, helpfulness: null, engagement: null, comment: null,
        }))).toBe("DUPLICATE_FEEDBACK");
    });

    test("closed, foreign and missing requests are refused; results and insights are never readable", () => {
        const answer = { overall: 3, clarity: null, pace: null, helpfulness: null, engagement: null, comment: null };
        expect(codeOf(() => tf.mockSubmitTeachingFeedback(9301, answer))).toBe("FEEDBACK_REQUEST_CLOSED");
        expect(codeOf(() => tf.mockSubmitTeachingFeedback(1, answer))).toBe("FEEDBACK_REQUEST_NOT_FOUND");
        expect(codeOf(() => tf.mockTeachingFeedbackResults(9301))).toBe("ACCESS_DENIED");
        expect(codeOf(() => tf.mockTrainerInsights({}))).toBe("ACCESS_DENIED");
        expect(codeOf(() => tf.mockTrainerInsightDetail(9002, {}))).toBe("ACCESS_DENIED");

        setMockViewer(OMAR);
        expect(codeOf(() => tf.mockCloseFeedbackRequest(9302))).toBe("NOT_REQUEST_OWNER");
        setMockViewer({ userId: 9006, role: "LEARNER", name: "Noah Nguyen" });
        expect(tf.mockMyFeedbackRequests()).toHaveLength(1);
        setMockViewer({ userId: 9099, role: "LEARNER", name: "Stranger" });
        expect(tf.mockMyFeedbackRequests()).toEqual([]);
        expect(codeOf(() => tf.mockSubmitTeachingFeedback(9302, answer))).toBe("NOT_ENROLLED_IN_COURSE");
    });
});

describe("admin", () => {
    beforeEach(() => setMockViewer(DEMO_VIEWERS.ADMIN));

    test("insights: every trainer, Omar flagged first", () => {
        const rows = tf.mockTrainerInsights({});
        expect(rows.map((r) => r.trainerName)).toEqual(["Omar Okafor", "Tara Trainer"]);
        expect(rows[0]).toMatchObject({ responseCount: 3, needsAttention: true, trend: "NONE" });
        expect(rows[0].averages.overall).toBe(2.7);
        expect(rows[1]).toMatchObject({ courseCount: 2, requestCount: 2, responseCount: 4, needsAttention: false });
        expect(rows[1].lastRequestAt).toBe("2026-12-01T09:00:00Z");

        expect(tf.mockTrainerInsights({ flaggedOnly: true }).map((r) => r.trainerId)).toEqual([9003]);
        expect(tf.mockTrainerInsights({ courseId: 9101 }).map((r) => r.trainerId)).toEqual([9002]);
        const december = tf.mockTrainerInsights({ from: "2026-12-01", to: "2026-12-31" });
        expect(december.find((r) => r.trainerId === 9002)?.responseCount).toBe(0);
        expect(codeOf(() => tf.mockTrainerInsights({ from: "2026-12-02", to: "2026-12-01" }))).toBe("INVALID_DATE_RANGE");
    });

    test("trend compares the two latest answered requests", () => {
        setMockViewer(DEMO_VIEWERS.TRAINER);
        tf.mockCloseFeedbackRequest(9302);
        tf.mockRequestTeachingFeedback({ courseId: 9102 });
        const newest = tf.mockMyTeachingFeedback()[0].requestId;
        for (const learner of [9006]) {
            setMockViewer({ userId: learner, role: "LEARNER", name: "x" });
            tf.mockSubmitTeachingFeedback(newest, { overall: 5, clarity: null, pace: null, helpfulness: null, engagement: null, comment: null });
        }
        setMockViewer(DEMO_VIEWERS.ADMIN);
        const tara = tf.mockTrainerInsights({}).find((r) => r.trainerId === 9002);
        expect(tara?.trend).toBe("UP");
        expect(tara?.trendDelta).toBe(0.8);
    });

    test("detail shows who wrote each answer; unknown trainer is 404", () => {
        const detail = tf.mockTrainerInsightDetail(9003, {});
        expect(detail.trainer.trainerName).toBe("Omar Okafor");
        expect(detail.requests[0].responses.map((r) => r.learnerName)).toEqual(["Leo Learner", "Mia Moreno", "Raj Rao"]);
        expect(detail.requests[0].responses[0].learnerEmail).toBe("leo.learner@m5.demo");
        expect(tf.mockTrainerInsightDetail(9002, { courseId: 9102 }).requests).toEqual([]);
        expect(codeOf(() => tf.mockTrainerInsightDetail(1, {}))).toBe("TRAINER_NOT_FOUND");
    });

    test("state survives a reload from sessionStorage and resets", () => {
        setMockViewer(DEMO_VIEWERS.LEARNER);
        tf.mockSubmitTeachingFeedback(9302, { overall: 4, clarity: null, pace: null, helpfulness: null, engagement: null, comment: null });
        tf.reloadTrainerFeedbackMocksFromStorage();
        expect(tf.mockMyFeedbackRequests()[0].answered).toBe(true);
        tf.resetTrainerFeedbackMocks();
        expect(tf.mockMyFeedbackRequests()[0].answered).toBe(false);
        window.sessionStorage.setItem(tf.TF_MOCK_STORAGE_KEY, "{broken");
        tf.reloadTrainerFeedbackMocksFromStorage();
        expect(tf.mockMyFeedbackRequests()).toHaveLength(1);
    });
});
