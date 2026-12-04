import { describe, expect, test } from "@jest/globals";

import { attemptAvailability } from "@/services/attempt-availability";
import type { Assessment, AttemptResult, AttemptStatus } from "@/types/assessment";

// One rule used by the quiz page AND the results page: what may the learner do next?
// It follows the backend's start() order: resume an open attempt -> quiz open? -> attempts left?

const NOW = Date.parse("2026-12-03T10:00:00Z");

type QuizRules = Pick<Assessment, "status" | "maxAttempts" | "dueAt" | "acceptingAttempts">;

function quiz(overrides: Partial<QuizRules> = {}): QuizRules {
    return { status: "PUBLISHED", maxAttempts: 3, dueAt: null, acceptingAttempts: true, ...overrides };
}

function attempt(attemptNumber: number, status: AttemptStatus = "SUBMITTED", deadlineAt: string | null = null)
    : AttemptResult {
    return {
        attemptId: 900 + attemptNumber, assessmentId: 101, userId: 7, attemptNumber, status,
        startedAt: "2026-12-03T09:00:00Z", deadlineAt, submittedAt: status === "SUBMITTED" ? "2026-12-03T09:10:00Z" : null,
        score: null, earnedPoints: null, totalPoints: null, passingScore: 70, passed: null, answers: [],
    };
}

describe("attemptAvailability", () => {
    test("no attempts yet: start, 0 of 3 used", () => {
        const result = attemptAvailability(quiz(), [], NOW);

        expect(result.action).toEqual({ kind: "start" });
        expect(result.used).toBe(0);
        expect(result.remaining).toBe(3);
        expect(result.usedText).toBe("0 of 3 attempts used");
    });

    test("attempts left: start again", () => {
        const result = attemptAvailability(quiz(), [attempt(1), attempt(2, "EXPIRED")], NOW);

        expect(result.action).toEqual({ kind: "start" });
        expect(result.remaining).toBe(1);
        expect(result.usedText).toBe("2 of 3 attempts used");
    });

    test("3 of 3 used: blocked with 'No attempts left'", () => {
        const result = attemptAvailability(quiz(), [attempt(1), attempt(2), attempt(3)], NOW);

        expect(result.action).toEqual({ kind: "blocked", reason: "NO_ATTEMPTS_LEFT", message: "No attempts left" });
        expect(result.remaining).toBe(0);
        expect(result.usedText).toBe("3 of 3 attempts used");
    });

    test("an attempt in progress with time left: resume it (it counts as used)", () => {
        const result = attemptAvailability(quiz(), [attempt(1), attempt(2, "IN_PROGRESS", "2026-12-03T10:05:00Z")], NOW);

        expect(result.action).toEqual({ kind: "resume", attemptId: 902 });
        expect(result.usedText).toBe("2 of 3 attempts used");
    });

    test("an attempt in progress with no time limit: resume", () => {
        expect(attemptAvailability(quiz(), [attempt(1, "IN_PROGRESS")], NOW).action)
            .toEqual({ kind: "resume", attemptId: 901 });
    });

    test("deadline passed but still inside the 30 s grace: resume (the server still accepts it)", () => {
        const result = attemptAvailability(quiz(), [attempt(1, "IN_PROGRESS", "2026-12-03T09:59:40Z")], NOW);
        expect(result.action).toEqual({ kind: "resume", attemptId: 901 });
    });

    test("time ran out on the open attempt: no resume; it is used up, so start a new one if any are left", () => {
        const expired = attempt(1, "IN_PROGRESS", "2026-12-03T09:50:00Z");

        expect(attemptAvailability(quiz(), [expired], NOW).action).toEqual({ kind: "start" });
        expect(attemptAvailability(quiz({ maxAttempts: 1 }), [expired], NOW).action)
            .toEqual({ kind: "blocked", reason: "NO_ATTEMPTS_LEFT", message: "No attempts left" });
    });

    test("the server lets you finish an open attempt even after the quiz was closed", () => {
        const result = attemptAvailability(quiz({ status: "CLOSED", acceptingAttempts: false }),
            [attempt(1, "IN_PROGRESS", "2026-12-03T10:05:00Z")], NOW);
        expect(result.action).toEqual({ kind: "resume", attemptId: 901 });
    });

    test("CLOSED: blocked with 'This quiz is closed.'", () => {
        const result = attemptAvailability(quiz({ status: "CLOSED", acceptingAttempts: false }), [attempt(1)], NOW);
        expect(result.action).toEqual({ kind: "blocked", reason: "CLOSED", message: "This quiz is closed." });
    });

    test("due date passed: blocked with 'The due date has passed.'", () => {
        const result = attemptAvailability(
            quiz({ dueAt: "2026-12-03T09:00:00Z", acceptingAttempts: false }), [], NOW);
        expect(result.action).toEqual({ kind: "blocked", reason: "PAST_DUE", message: "The due date has passed." });
    });

    test("closed AND all used: the server checks 'closed' first, so the page says closed", () => {
        const result = attemptAvailability(quiz({ status: "CLOSED", acceptingAttempts: false, maxAttempts: 1 }),
            [attempt(1)], NOW);
        expect(result.action).toMatchObject({ kind: "blocked", reason: "CLOSED" });
    });

    test("any other reason the server gives for not accepting: a general message", () => {
        const result = attemptAvailability(quiz({ status: "DRAFT", acceptingAttempts: false }), [], NOW);
        expect(result.action).toEqual({
            kind: "blocked", reason: "NOT_OPEN", message: "This quiz is not accepting attempts.",
        });
    });

    test("never reports a negative number left (the trainer may lower max attempts)", () => {
        const result = attemptAvailability(quiz({ maxAttempts: 1 }), [attempt(1), attempt(2)], NOW);
        expect(result.remaining).toBe(0);
        expect(result.usedText).toBe("2 of 1 attempts used");
    });
});
