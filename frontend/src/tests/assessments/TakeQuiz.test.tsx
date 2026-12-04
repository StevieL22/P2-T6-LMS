import { afterEach, beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { act, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import TakeQuiz from "@/components/organisms/TakeQuiz/TakeQuiz";
import { setViewAs } from "@/services/assessment-session";
import { mockStartAttempt, resetAssessmentMocks } from "@/services/mocks/assessments.mock";

// Mock mode, viewed as learner 7. Quiz 101 "Java Basics Quiz": 15-minute limit, 3 attempts, pass mark 70%.
// Q1 (2 points): int (right) / String / boolean.  Q2 true/false (1 point): True (right) / False.

const NOW = new Date("2026-12-03T10:00:00Z");

beforeEach(() => {
    jest.useFakeTimers();
    jest.setSystemTime(NOW);
    process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    localStorage.clear();
    setViewAs("LEARNER");
    resetAssessmentMocks();
});

afterEach(() => {
    jest.useRealTimers();
});

function user() {
    return userEvent.setup({ advanceTimers: jest.advanceTimersByTime });
}

async function answer(questionNumber: number, optionText: string, u = user()) {
    const group = screen.getByRole("radiogroup", { name: new RegExp(`^${questionNumber}\\.`) });
    await u.click(within(group).getByRole("radio", { name: optionText }));
}

describe("TakeQuiz", () => {
    test("starts an attempt and shows the questions with the server's countdown", async () => {
        render(<TakeQuiz assessmentId={101} />);

        expect(await screen.findByRole("heading", { name: "Java Basics Quiz" })).toBeInTheDocument();
        expect(screen.getByText("Attempt 1 of 3")).toBeInTheDocument();
        expect(screen.getByRole("timer")).toHaveTextContent("15:00");
        expect(screen.getAllByRole("radiogroup")).toHaveLength(2);
        expect(screen.getByText("0 of 2 answered")).toBeInTheDocument();
    });

    test("nothing on the page reveals the correct answer", async () => {
        const { container } = render(<TakeQuiz assessmentId={101} />);
        await screen.findByRole("heading", { name: "Java Basics Quiz" });

        expect(container.innerHTML).not.toMatch(/correct/i);
    });

    test("answer and submit: score, pass/fail and right/wrong per answer", async () => {
        const u = user();
        render(<TakeQuiz assessmentId={101} />);
        await screen.findByRole("heading", { name: "Java Basics Quiz" });

        await answer(1, "int", u);
        await answer(2, "False", u);
        expect(screen.getByText("2 of 2 answered")).toBeInTheDocument();
        await u.click(screen.getByRole("button", { name: "Submit answers" }));

        expect(await screen.findByText("66%")).toBeInTheDocument();
        expect(screen.getByText("Failed")).toBeInTheDocument();
        expect(screen.getByRole("listitem", { name: "Question 1" })).toHaveTextContent("Correct");
        expect(screen.getByRole("listitem", { name: "Question 2" })).toHaveTextContent("Incorrect");
        expect(screen.queryByRole("button", { name: "Submit answers" })).not.toBeInTheDocument();
        expect(screen.getByRole("link", { name: "Back to quiz" })).toHaveAttribute("href", "/assessments/101");
    });

    test("all right answers pass", async () => {
        const u = user();
        render(<TakeQuiz assessmentId={101} />);
        await screen.findByRole("heading", { name: "Java Basics Quiz" });

        await answer(1, "int", u);
        await answer(2, "True", u);
        await u.click(screen.getByRole("button", { name: "Submit answers" }));

        expect(await screen.findByText("100%")).toBeInTheDocument();
        expect(screen.getByText("Passed")).toBeInTheDocument();
    });

    test("coming back to an open attempt resumes it", async () => {
        mockStartAttempt({ userId: 7, role: "LEARNER" }, 101);
        jest.setSystemTime(new Date(NOW.getTime() + 5 * 60_000));

        render(<TakeQuiz assessmentId={101} />);

        expect(await screen.findByText(/Resuming your attempt/)).toBeInTheDocument();
        expect(screen.getByRole("timer")).toHaveTextContent("10:00");
    });

    test("when the timer runs out the answers are submitted automatically", async () => {
        const u = user();
        render(<TakeQuiz assessmentId={101} />);
        await screen.findByRole("heading", { name: "Java Basics Quiz" });
        await answer(1, "int", u);

        await act(async () => {
            jest.advanceTimersByTime(15 * 60_000 + 1_000);
        });

        expect(await screen.findByText("66%")).toBeInTheDocument();
    });

    test("too late for the server: the attempt expired message is shown", async () => {
        const u = user();
        render(<TakeQuiz assessmentId={101} />);
        await screen.findByRole("heading", { name: "Java Basics Quiz" });

        // e.g. the laptop slept: the browser timer never fired, but the server deadline passed.
        jest.setSystemTime(new Date(NOW.getTime() + 20 * 60_000));
        await u.click(screen.getByRole("button", { name: "Submit answers" }));

        expect(await screen.findByRole("alert")).toHaveTextContent("The time limit for this attempt has passed.");
    });

    test("no attempts left: the server's message is shown instead of the quiz", async () => {
        render(<TakeQuiz assessmentId={105} />);

        expect(await screen.findByRole("alert")).toHaveTextContent(/used all 1 attempt/);
        expect(screen.queryByRole("radiogroup")).not.toBeInTheDocument();
    });

    test("a quiz without a time limit has no countdown", async () => {
        render(<TakeQuiz assessmentId={201} />);
        expect(await screen.findByText("No time limit")).toBeInTheDocument();
    });

    test("shows loading first", () => {
        render(<TakeQuiz assessmentId={101} />);
        expect(screen.getByRole("status")).toHaveTextContent("Starting your attempt...");
    });
});
