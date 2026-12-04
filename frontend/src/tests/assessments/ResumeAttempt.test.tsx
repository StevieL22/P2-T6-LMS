import { afterEach, beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Activity, type ReactNode } from "react";

import { AttemptHistoryTable } from "@/components/organisms/AttemptHistory/AttemptHistory";
import TakeQuiz from "@/components/organisms/TakeQuiz/TakeQuiz";
import api from "@/services/api";
import { setViewAs } from "@/services/assessment-session";
import { mockGetAssessment, mockStartAttempt, resetAssessmentMocks } from "@/services/mocks/assessments.mock";
import type { AttemptResult, AttemptStart } from "@/types/assessment";

// The bug: next.config has cacheComponents: true, so Next 16 keeps a page you leave alive inside a
// hidden React <Activity> - WITH its state. Coming back to /take showed the previous attempt's result
// (e.g. attempt 2, 0%, Failed) instead of the attempt in progress. We reproduce that with <Activity>.

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn(), put: jest.fn(), patch: jest.fn(), delete: jest.fn() },
}));

const LEARNER = { userId: 7, role: "LEARNER" } as const;

beforeEach(() => {
    jest.useFakeTimers();
    jest.setSystemTime(new Date("2026-12-03T10:00:00Z"));
    process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    localStorage.clear();
    setViewAs("LEARNER");
    resetAssessmentMocks();
    jest.clearAllMocks();
});

afterEach(() => {
    jest.useRealTimers();
});

function user() {
    return userEvent.setup({ advanceTimers: jest.advanceTimersByTime });
}

function page(mode: "visible" | "hidden"): ReactNode {
    return <Activity mode={mode}><TakeQuiz assessmentId={101} /></Activity>;
}

describe("Resume after leaving /take (Next keeps the page's state)", () => {
    test("mock mode: coming back shows the attempt in progress, not the last attempt's result", async () => {
        const u = user();
        const { rerender } = render(page("visible"));
        expect(await screen.findByText("Attempt 1 of 3")).toBeInTheDocument();

        await u.click(screen.getByRole("button", { name: "Submit answers" }));   // nothing answered -> 0%
        expect(await screen.findByText("Failed")).toBeInTheDocument();

        rerender(page("hidden"));                     // the learner leaves the page...
        mockStartAttempt(LEARNER, 101);               // ...and starts attempt 2 elsewhere ("Reattempt")
        rerender(page("visible"));                    // then comes back via "Resume quiz"

        expect(await screen.findByText("Attempt 2 of 3")).toBeInTheDocument();
        expect(screen.getByText("Resuming your attempt in progress.")).toBeInTheDocument();
        expect(screen.getAllByRole("radiogroup")).toHaveLength(2);
        expect(screen.getByRole("timer")).toBeInTheDocument();
        expect(screen.queryByText("Failed")).not.toBeInTheDocument();
        expect(screen.queryByText("0%")).not.toBeInTheDocument();
    });

    test("answers chosen in an earlier attempt are not carried into the resumed one", async () => {
        const u = user();
        const { rerender } = render(page("visible"));
        await screen.findByText("Attempt 1 of 3");
        await u.click(within(screen.getByRole("radiogroup", { name: /^2\./ })).getByRole("radio", { name: "False" }));
        await u.click(screen.getByRole("button", { name: "Submit answers" }));
        await screen.findByText("Failed");

        rerender(page("hidden"));
        mockStartAttempt(LEARNER, 101);
        rerender(page("visible"));

        expect(await screen.findByText("0 of 2 answered")).toBeInTheDocument();
        screen.getAllByRole("radio").forEach((radio) => expect(radio).not.toBeChecked());
    });

    test("real API path: a new start call is made and its resumed IN_PROGRESS attempt is shown", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        const quiz = mockGetAssessment(LEARNER, 101);
        const started = (attemptId: number, attemptNumber: number, resumed: boolean): AttemptStart => ({
            attemptId, assessmentId: 101, attemptNumber, maxAttempts: 3, startedAt: "2026-12-03T10:00:00Z",
            deadlineAt: "2026-12-03T10:15:00Z", resumed, assessment: quiz,
        });
        const submitted: AttemptResult = {
            attemptId: 500, assessmentId: 101, userId: 7, attemptNumber: 2, status: "SUBMITTED",
            startedAt: "2026-12-03T10:00:00Z", deadlineAt: "2026-12-03T10:15:00Z", submittedAt: "2026-12-03T10:01:00Z",
            score: 0, earnedPoints: 0, totalPoints: 3, passingScore: 70, passed: false, answers: [],
        };
        jest.mocked(api.post)
            .mockResolvedValueOnce({ data: started(500, 2, false) })    // POST /assessments/101/attempts
            .mockResolvedValueOnce({ data: submitted })                  // POST /attempts/500/submit
            .mockResolvedValueOnce({ data: started(501, 3, true) });    // POST again -> 200, resumed

        const u = user();
        const { rerender } = render(page("visible"));
        await screen.findByText("Attempt 2 of 3");
        await u.click(screen.getByRole("button", { name: "Submit answers" }));
        await screen.findByText("Failed");

        rerender(page("hidden"));
        rerender(page("visible"));

        expect(await screen.findByText("Attempt 3 of 3")).toBeInTheDocument();
        expect(screen.getByText("Resuming your attempt in progress.")).toBeInTheDocument();
        expect(screen.queryByText("Failed")).not.toBeInTheDocument();
        const startCalls = jest.mocked(api.post).mock.calls.filter(([url]) => url === "/api/v1/assessments/101/attempts");
        expect(startCalls).toHaveLength(2);
    });
});

describe("Attempt history: an attempt in progress offers Resume, not View result", () => {
    test("IN_PROGRESS with time left: a Resume link to the take page", () => {
        const inProgress: AttemptResult = {
            attemptId: 902, assessmentId: 101, userId: 7, attemptNumber: 2, status: "IN_PROGRESS",
            startedAt: "2026-12-03T09:55:00Z", deadlineAt: "2026-12-03T10:10:00Z", submittedAt: null,
            score: null, earnedPoints: null, totalPoints: null, passingScore: 70, passed: null, answers: [],
        };
        const done: AttemptResult = { ...inProgress, attemptId: 901, attemptNumber: 1, status: "SUBMITTED",
            submittedAt: "2026-12-03T09:00:00Z", score: 0, earnedPoints: 0, totalPoints: 3, passed: false };

        render(<AttemptHistoryTable assessmentId={101} attempts={[done, inProgress]} />);

        const rows = screen.getAllByRole("row");
        expect(within(rows[1]).getByRole("link", { name: "View result" }))
            .toHaveAttribute("href", "/assessments/101/results/901");
        expect(within(rows[2]).getByRole("link", { name: "Resume" })).toHaveAttribute("href", "/assessments/101/take");
        expect(within(rows[2]).queryByRole("link", { name: "View result" })).not.toBeInTheDocument();
    });

    test("IN_PROGRESS whose time ran out (not yet marked EXPIRED): no Resume, no result link", () => {
        const stale: AttemptResult = {
            attemptId: 903, assessmentId: 101, userId: 7, attemptNumber: 1, status: "IN_PROGRESS",
            startedAt: "2026-12-03T09:00:00Z", deadlineAt: "2026-12-03T09:15:00Z", submittedAt: null,
            score: null, earnedPoints: null, totalPoints: null, passingScore: 70, passed: null, answers: [],
        };

        render(<AttemptHistoryTable assessmentId={101} attempts={[stale]} />);

        const row = screen.getAllByRole("row")[1];
        expect(within(row).queryByRole("link")).not.toBeInTheDocument();
        expect(within(row).getByText("Time ran out")).toBeInTheDocument();
    });
});
