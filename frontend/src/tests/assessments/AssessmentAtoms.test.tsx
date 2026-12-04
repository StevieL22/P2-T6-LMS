import { afterEach, beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { act, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import CountdownTimer from "@/components/atoms/CountdownTimer/CountdownTimer";
import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import PassFailBadge from "@/components/atoms/PassFailBadge/PassFailBadge";
import StatusBadge from "@/components/atoms/StatusBadge/StatusBadge";
import AttemptResultView from "@/components/molecules/AttemptResultView/AttemptResultView";
import EmptyState from "@/components/molecules/EmptyState/EmptyState";
import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import ViewAsToggle from "@/components/molecules/ViewAsToggle/ViewAsToggle";
import { getCurrentUser, setViewAs } from "@/services/assessment-session";
import type { ApiError, AssessmentStatus, AttemptResult, QuestionView } from "@/types/assessment";

describe("StatusBadge", () => {
    test.each<[AssessmentStatus, string]>([
        ["DRAFT", "Draft"],
        ["PUBLISHED", "Published"],
        ["CLOSED", "Closed"],
        ["ARCHIVED", "Archived"],
    ])("%s is shown as %s", (status, label) => {
        render(<StatusBadge status={status} />);
        expect(screen.getByText(label)).toBeInTheDocument();
    });
});

describe("PassFailBadge", () => {
    test("passed / failed / not graded", () => {
        const { rerender } = render(<PassFailBadge passed={true} />);
        expect(screen.getByText("Passed")).toBeInTheDocument();
        rerender(<PassFailBadge passed={false} />);
        expect(screen.getByText("Failed")).toBeInTheDocument();
        rerender(<PassFailBadge passed={null} />);
        expect(screen.getByText("Not graded")).toBeInTheDocument();
    });
});

describe("LoadingIndicator and EmptyState", () => {
    test("show their text", () => {
        render(<><LoadingIndicator label="Loading quizzes..." /><EmptyState message="No quizzes yet." /></>);
        expect(screen.getByRole("status")).toHaveTextContent("Loading quizzes...");
        expect(screen.getByText("No quizzes yet.")).toBeInTheDocument();
    });
});

describe("CountdownTimer (display only - the server's deadline is what counts)", () => {
    beforeEach(() => {
        jest.useFakeTimers();
        jest.setSystemTime(new Date("2026-12-03T10:00:00Z"));
    });

    afterEach(() => {
        jest.useRealTimers();
    });

    test("counts down to the deadline every second", () => {
        render(<CountdownTimer deadlineAt="2026-12-03T10:15:00Z" onExpire={jest.fn()} />);
        expect(screen.getByRole("timer")).toHaveTextContent("15:00");

        act(() => {
            jest.advanceTimersByTime(61_000);
        });

        expect(screen.getByRole("timer")).toHaveTextContent("13:59");
    });

    test("calls onExpire once when time runs out", () => {
        const onExpire = jest.fn();
        render(<CountdownTimer deadlineAt="2026-12-03T10:00:03Z" onExpire={onExpire} />);

        act(() => {
            jest.advanceTimersByTime(10_000);
        });

        expect(screen.getByRole("timer")).toHaveTextContent("Time is up");
        expect(onExpire).toHaveBeenCalledTimes(1);
    });

    test("warns in the last minute", () => {
        render(<CountdownTimer deadlineAt="2026-12-03T10:00:45Z" onExpire={jest.fn()} />);
        expect(screen.getByRole("timer")).toHaveAttribute("data-warning", "true");
    });

    test("no deadline means no time limit", () => {
        render(<CountdownTimer deadlineAt={null} onExpire={jest.fn()} />);
        expect(screen.getByText("No time limit")).toBeInTheDocument();
    });
});

describe("ErrorAlert shows my ApiError", () => {
    const error: ApiError = {
        timestamp: "2026-12-03T10:00:00Z", status: 400, code: "VALIDATION_FAILED",
        message: "The request has invalid fields.", path: "/api/v1/courses/1/assessments",
        fieldErrors: [{ field: "title", message: "must not be blank" }], traceId: "abc-123",
    };

    test("message, field errors and the trace id to quote", () => {
        render(<ErrorAlert error={error} />);

        const alert = screen.getByRole("alert");
        expect(alert).toHaveTextContent("The request has invalid fields.");
        expect(alert).toHaveTextContent("title: must not be blank");
        expect(alert).toHaveTextContent("Reference: abc-123");
    });

    test("offers a retry when given one", async () => {
        const onRetry = jest.fn();
        render(<ErrorAlert error={{ ...error, fieldErrors: [], traceId: null }} onRetry={onRetry} />);

        await userEvent.click(screen.getByRole("button", { name: "Try again" }));

        expect(onRetry).toHaveBeenCalled();
        expect(screen.queryByText(/Reference/)).not.toBeInTheDocument();
    });
});

describe("ViewAsToggle (dev only)", () => {
    beforeEach(() => {
        localStorage.clear();
        setViewAs("TRAINER");
    });

    test("switches between trainer and learner", async () => {
        render(<ViewAsToggle />);
        expect(screen.getByRole("button", { name: "Trainer" })).toHaveAttribute("aria-pressed", "true");

        await userEvent.click(screen.getByRole("button", { name: "Learner" }));

        expect(getCurrentUser().role).toBe("LEARNER");
        expect(screen.getByRole("button", { name: "Learner" })).toHaveAttribute("aria-pressed", "true");
        expect(screen.getByRole("button", { name: "Trainer" })).toHaveAttribute("aria-pressed", "false");
    });
});

describe("AttemptResultView", () => {
    const questions: QuestionView[] = [
        { id: 10, prompt: "Which type holds whole numbers?", type: "SINGLE_CHOICE", points: 2, position: 1,
            options: [{ id: 20, text: "int", position: 1 }, { id: 21, text: "String", position: 2 }] },
        { id: 11, prompt: "Java is statically typed.", type: "TRUE_FALSE", points: 1, position: 2,
            options: [{ id: 23, text: "True", position: 1 }, { id: 24, text: "False", position: 2 }] },
    ];
    const result: AttemptResult = {
        attemptId: 900, assessmentId: 50, userId: 7, attemptNumber: 2, status: "SUBMITTED",
        startedAt: "2026-12-03T09:55:00Z", deadlineAt: null, submittedAt: "2026-12-03T10:00:00Z",
        score: 66, earnedPoints: 2, totalPoints: 3, passingScore: 70, passed: false,
        answers: [{ questionId: 10, selectedOptionId: 20, correct: true, pointsAwarded: 2 }],
    };

    test("score, points, pass mark and result", () => {
        render(<AttemptResultView result={result} questions={questions} />);

        expect(screen.getByText("Attempt 2")).toBeInTheDocument();
        expect(screen.getByText("66%")).toBeInTheDocument();
        expect(screen.getByText("2 / 3 points")).toBeInTheDocument();
        expect(screen.getByText("Pass mark: 70%")).toBeInTheDocument();
        expect(screen.getByText("Failed")).toBeInTheDocument();
    });

    test("each question shows MY answer and right/wrong - never the correct option", () => {
        render(<AttemptResultView result={result} questions={questions} />);

        const q1 = screen.getByRole("listitem", { name: "Question 1" });
        expect(q1).toHaveTextContent("Your answer: int");
        expect(q1).toHaveTextContent("Correct");
        const q2 = screen.getByRole("listitem", { name: "Question 2" });
        expect(q2).toHaveTextContent("Not answered");
        expect(q2).not.toHaveTextContent("True");   // the right answer is not revealed
    });

    test("an expired attempt explains itself", () => {
        render(<AttemptResultView result={{ ...result, status: "EXPIRED", score: null, earnedPoints: null,
            totalPoints: null, passed: null, answers: [] }} />);

        expect(screen.getByText(/time limit ran out/i)).toBeInTheDocument();
        expect(screen.getByText("Not graded")).toBeInTheDocument();
    });
});
