import { afterEach, beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";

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
    mockStartAttempt,
    mockSubmitAttempt,
    mockUpdateDraft,
    mockUpdateSettings,
    resetAssessmentMocks,
} from "@/services/mocks/assessments.mock";
import type { Assessment, CreateAssessmentRequest, CurrentUser, LifecycleAction } from "@/types/assessment";

// The mock is an in-memory copy of the backend rules, so mock-mode demos behave like the real API.
// Seed: course 1 (trainer 5) has 101 Java Basics PUBLISHED (15 min, 3 attempts), 102 OOP DRAFT,
// 103 Collections CLOSED, 104 ARCHIVED, 105 Exceptions PUBLISHED (1 attempt, already used by learner 7).
// Course 2 (trainer 5): 201 PUBLISHED, 202 Java Coding Practice PUBLISHED (see CodingQuestions.test.tsx). Course 3 (trainer 6): 301 PUBLISHED; learner 7 is NOT enrolled.

const TRAINER: CurrentUser = { userId: 5, role: "TRAINER" };
const OTHER_TRAINER: CurrentUser = { userId: 6, role: "TRAINER" };
const LEARNER: CurrentUser = { userId: 7, role: "LEARNER" };
const ADMIN: CurrentUser = { userId: 1, role: "ADMIN" };
const NOW = new Date("2026-12-03T10:00:00Z");

beforeEach(() => {
    jest.useFakeTimers();
    jest.setSystemTime(NOW);
    resetAssessmentMocks();
});

afterEach(() => {
    jest.useRealTimers();
});

function expectApiError(call: () => unknown, status: number, code: string) {
    try {
        call();
    } catch (error) {
        expect(error).toBeInstanceOf(MockApiError);
        expect(error).toMatchObject({ status, code });
        return;
    }
    throw new Error(`expected ${status} ${code} but nothing was thrown`);
}

function validRequest(overrides: Partial<CreateAssessmentRequest> = {}): CreateAssessmentRequest {
    return {
        title: "New Quiz",
        description: null,
        passingScore: 50,
        maxAttempts: 2,
        timeLimitMinutes: null,
        dueAt: null,
        questions: [
            {
                prompt: "2 + 2 = ?",
                type: "SINGLE_CHOICE",
                points: 2,
                options: [
                    { text: "4", correct: true },
                    { text: "5", correct: false },
                ],
            },
            { prompt: "Java is typed", type: "TRUE_FALSE", points: 1, options: [
                { text: "True", correct: true },
                { text: "False", correct: false },
            ] },
        ],
        ...overrides,
    };
}

/** The option ids of a quiz, looked up from the TRAINER's view (which shows the answers). */
function answerKey(assessmentId: number): { right: [number, number][]; wrong: [number, number][] } {
    const quiz: Assessment = mockGetAssessment(TRAINER, assessmentId);
    return {
        right: quiz.questions.map((q) => [q.id, q.options.find((o) => o.correct)!.id]),
        wrong: quiz.questions.map((q) => [q.id, q.options.find((o) => !o.correct)!.id]),
    };
}

function answers(pairs: [number, number][]) {
    return { answers: pairs.map(([questionId, selectedOptionId]) => ({ questionId, selectedOptionId })) };
}

describe("listing and viewing", () => {
    test("the course trainer sees every status", () => {
        expect(mockListForCourse(TRAINER, 1).map((a) => a.status)).toEqual(
            ["PUBLISHED", "DRAFT", "CLOSED", "ARCHIVED", "PUBLISHED"]);
    });

    test("learners only see PUBLISHED and CLOSED", () => {
        expect(mockListForCourse(LEARNER, 1).map((a) => a.id)).toEqual([101, 103, 105]);
    });

    test("learners not enrolled in the course are refused", () => {
        expectApiError(() => mockListForCourse(LEARNER, 3), 403, "NOT_ENROLLED");
    });

    test("a trainer of another course is refused, an admin is not", () => {
        expectApiError(() => mockListForCourse(OTHER_TRAINER, 1), 403, "NOT_COURSE_OWNER");
        expect(mockListForCourse(ADMIN, 1)).toHaveLength(5);
    });

    test("summaries say whether the quiz accepts attempts", () => {
        const [java, , closed] = mockListForCourse(TRAINER, 1);
        expect(java).toMatchObject({ title: "Java Basics Quiz", acceptingAttempts: true, questionCount: 2, totalPoints: 3 });
        expect(closed.acceptingAttempts).toBe(false);
    });

    test("learners NEVER get the correct answers; trainers do", () => {
        const learnerView = mockGetAssessment(LEARNER, 101);
        const trainerView = mockGetAssessment(TRAINER, 101);

        expect(JSON.stringify(learnerView)).not.toContain("correct");
        expect(trainerView.questions[0].options.filter((o) => o.correct)).toHaveLength(1);
    });

    test("drafts are hidden from learners (404, not 403)", () => {
        expectApiError(() => mockGetAssessment(LEARNER, 102), 404, "ASSESSMENT_NOT_FOUND");
        expectApiError(() => mockGetAssessment(TRAINER, 999), 404, "ASSESSMENT_NOT_FOUND");
    });

    test("returned objects are copies, so the UI can't change the mock's data by accident", () => {
        mockGetAssessment(TRAINER, 101).title = "changed";
        expect(mockGetAssessment(TRAINER, 101).title).toBe("Java Basics Quiz");
    });
});

describe("creating and editing", () => {
    test("a trainer creates a DRAFT quiz in their course", () => {
        const created = mockCreateAssessment(TRAINER, 1, validRequest());

        expect(created).toMatchObject({ courseId: 1, status: "DRAFT", totalPoints: 3, acceptingAttempts: false });
        expect(created.questions.map((q) => q.position)).toEqual([1, 2]);
        expect(mockListForCourse(TRAINER, 1).map((a) => a.id)).toContain(created.id);
    });

    test("every question needs exactly one correct option", () => {
        const twoCorrect = validRequest();
        twoCorrect.questions[0].options[1].correct = true;
        expectApiError(() => mockCreateAssessment(TRAINER, 1, twoCorrect), 400, "INVALID_QUESTION");

        const noneCorrect = validRequest();
        noneCorrect.questions[0].options[0].correct = false;
        expectApiError(() => mockCreateAssessment(TRAINER, 1, noneCorrect), 400, "INVALID_QUESTION");
    });

    test("blank title is a validation error with a field error", () => {
        try {
            mockCreateAssessment(TRAINER, 1, validRequest({ title: "  " }));
            throw new Error("expected an error");
        } catch (error) {
            expect(error).toMatchObject({ status: 400, code: "VALIDATION_FAILED" });
            expect((error as MockApiError).fieldErrors).toEqual([{ field: "title", message: expect.any(String) }]);
        }
    });

    test("learners and other trainers cannot create", () => {
        expectApiError(() => mockCreateAssessment(LEARNER, 1, validRequest()), 403, "ACCESS_DENIED");
        expectApiError(() => mockCreateAssessment(OTHER_TRAINER, 1, validRequest()), 403, "NOT_COURSE_OWNER");
    });

    test("a DRAFT can be replaced; a PUBLISHED quiz cannot", () => {
        const updated = mockUpdateDraft(TRAINER, 102, validRequest({ title: "OOP v2" }));
        expect(updated.title).toBe("OOP v2");

        expectApiError(() => mockUpdateDraft(TRAINER, 101, validRequest()), 409, "ASSESSMENT_NOT_EDITABLE");
    });

    test("settings can change while PUBLISHED, but a due date must be in the future", () => {
        const updated = mockUpdateSettings(TRAINER, 101, { maxAttempts: 5, timeLimitMinutes: null, dueAt: null });
        expect(updated).toMatchObject({ maxAttempts: 5, timeLimitMinutes: null });

        expectApiError(() => mockUpdateSettings(TRAINER, 101,
            { maxAttempts: 5, timeLimitMinutes: 10, dueAt: "2026-12-01T00:00:00Z" }), 400, "INVALID_SETTINGS");
        expectApiError(() => mockUpdateSettings(TRAINER, 104, { maxAttempts: 5, timeLimitMinutes: null, dueAt: null }),
            409, "ASSESSMENT_NOT_EDITABLE");
    });
});

describe("lifecycle", () => {
    test("DRAFT -> PUBLISHED -> CLOSED -> PUBLISHED -> ARCHIVED", () => {
        expect(mockChangeStatus(TRAINER, 102, "publish").status).toBe("PUBLISHED");
        expect(mockChangeStatus(TRAINER, 102, "close").status).toBe("CLOSED");
        expect(mockChangeStatus(TRAINER, 102, "reopen").status).toBe("PUBLISHED");
        expect(mockChangeStatus(TRAINER, 102, "archive").status).toBe("ARCHIVED");
    });

    test("publishing sets publishedAt", () => {
        expect(mockChangeStatus(TRAINER, 102, "publish").publishedAt).toBe(NOW.toISOString());
    });

    test.each<[number, LifecycleAction]>([
        [101, "publish"],
        [102, "close"],
        [101, "reopen"],
        [102, "archive"],
        [104, "reopen"],
    ])("quiz %i cannot %s from its current status (409)", (id, action) => {
        expectApiError(() => mockChangeStatus(TRAINER, id, action), 409, "INVALID_STATUS_TRANSITION");
    });

    test("soft delete hides the quiz but keeps it out of every list", () => {
        mockDeleteAssessment(TRAINER, 102);

        expect(mockListForCourse(TRAINER, 1).map((a) => a.id)).not.toContain(102);
        expectApiError(() => mockGetAssessment(TRAINER, 102), 404, "ASSESSMENT_NOT_FOUND");
    });
});

describe("taking a quiz", () => {
    test("start records the server deadline from the time limit, without answers", () => {
        const started = mockStartAttempt(LEARNER, 101);

        expect(started).toMatchObject({ assessmentId: 101, attemptNumber: 1, maxAttempts: 3, resumed: false });
        expect(started.startedAt).toBe(NOW.toISOString());
        expect(started.deadlineAt).toBe("2026-12-03T10:15:00.000Z");
        expect(JSON.stringify(started.assessment)).not.toContain("correct");
    });

    test("starting again resumes the open attempt", () => {
        const first = mockStartAttempt(LEARNER, 101);
        const again = mockStartAttempt(LEARNER, 101);

        expect(again).toMatchObject({ attemptId: first.attemptId, resumed: true });
    });

    test("all-correct answers score 100 and pass", () => {
        const { attemptId } = mockStartAttempt(LEARNER, 101);

        const result = mockSubmitAttempt(LEARNER, attemptId, answers(answerKey(101).right));

        expect(result).toMatchObject({ status: "SUBMITTED", score: 100, earnedPoints: 3, totalPoints: 3, passed: true });
        expect(result.answers.every((a) => a.correct)).toBe(true);
    });

    test("score is rounded down: 2 of 3 points is 66 and fails a 70% pass mark", () => {
        const { attemptId } = mockStartAttempt(LEARNER, 101);
        const key = answerKey(101);

        const result = mockSubmitAttempt(LEARNER, attemptId, answers([key.right[0], key.wrong[1]]));

        expect(result).toMatchObject({ score: 66, earnedPoints: 2, passed: false });
    });

    test("unanswered questions score zero", () => {
        const { attemptId } = mockStartAttempt(LEARNER, 101);
        expect(mockSubmitAttempt(LEARNER, attemptId, answers([])).score).toBe(0);
    });

    test("an option from another question is rejected", () => {
        const { attemptId } = mockStartAttempt(LEARNER, 101);
        const key = answerKey(101);
        expectApiError(() => mockSubmitAttempt(LEARNER, attemptId, answers([[key.right[0][0], key.right[1][1]]])),
            400, "INVALID_ANSWER");
    });

    test("submitting twice is a conflict", () => {
        const { attemptId } = mockStartAttempt(LEARNER, 101);
        mockSubmitAttempt(LEARNER, attemptId, answers([]));
        expectApiError(() => mockSubmitAttempt(LEARNER, attemptId, answers([])), 409, "ATTEMPT_NOT_IN_PROGRESS");
    });

    test("30 seconds of grace after the deadline, then the attempt EXPIRES and still counts", () => {
        const first = mockStartAttempt(LEARNER, 101);
        jest.setSystemTime(new Date(NOW.getTime() + 15 * 60_000 + 31_000));

        expectApiError(() => mockSubmitAttempt(LEARNER, first.attemptId, answers([])), 409, "ATTEMPT_TIME_EXPIRED");
        expect(mockGetAttempt(LEARNER, first.attemptId).status).toBe("EXPIRED");
        expect(mockStartAttempt(LEARNER, 101).attemptNumber).toBe(2);
    });

    test("submitting inside the grace period is accepted", () => {
        const { attemptId } = mockStartAttempt(LEARNER, 101);
        jest.setSystemTime(new Date(NOW.getTime() + 15 * 60_000 + 29_000));

        expect(mockSubmitAttempt(LEARNER, attemptId, answers([])).status).toBe("SUBMITTED");
    });

    test("no attempts left is a conflict", () => {
        expectApiError(() => mockStartAttempt(LEARNER, 105), 409, "MAX_ATTEMPTS_REACHED");
    });

    test("a CLOSED quiz accepts no new attempts", () => {
        expectApiError(() => mockStartAttempt(LEARNER, 103), 409, "ASSESSMENT_NOT_ACCEPTING_ATTEMPTS");
    });

    test("only learners take quizzes, and only in their courses", () => {
        expectApiError(() => mockStartAttempt(TRAINER, 101), 403, "ACCESS_DENIED");
        expectApiError(() => mockStartAttempt(LEARNER, 301), 403, "NOT_ENROLLED");
    });

    test("another learner cannot submit my attempt", () => {
        const { attemptId } = mockStartAttempt(LEARNER, 101);
        expectApiError(() => mockSubmitAttempt({ userId: 8, role: "LEARNER" }, attemptId, answers([])),
            403, "NOT_ATTEMPT_OWNER");
    });
});

describe("history and the trainer's view", () => {
    test("a learner sees only their own attempts, in order", () => {
        const history = mockMyAttempts(LEARNER, 103);
        expect(history).toHaveLength(1);
        expect(history[0]).toMatchObject({ userId: 7, attemptNumber: 1, score: 50, passed: false });
    });

    test("one attempt: owner, course trainer and admin may see it; another learner may not", () => {
        const [mine] = mockMyAttempts(LEARNER, 103);

        expect(mockGetAttempt(TRAINER, mine.attemptId).userId).toBe(7);
        expect(mockGetAttempt(ADMIN, mine.attemptId).userId).toBe(7);
        expectApiError(() => mockGetAttempt({ userId: 8, role: "LEARNER" }, mine.attemptId), 403, "NOT_ATTEMPT_OWNER");
        expectApiError(() => mockGetAttempt(LEARNER, 99999), 404, "ATTEMPT_NOT_FOUND");
    });

    test("the trainer pages through every learner's attempts", () => {
        const page = mockAssessmentAttempts(TRAINER, 101, 0, 1);

        expect(page).toMatchObject({ page: 0, size: 1, totalElements: 2, totalPages: 2 });
        expect(page.content).toHaveLength(1);
        expect(mockAssessmentAttempts(TRAINER, 101, 1, 1).content).toHaveLength(1);
    });

    test("learners cannot see everyone's attempts", () => {
        expectApiError(() => mockAssessmentAttempts(LEARNER, 101, 0, 20), 403, "ACCESS_DENIED");
    });
});
