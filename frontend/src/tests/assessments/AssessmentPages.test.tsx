import { afterEach, beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useParams } from "next/navigation";

import AssessmentDetailPage from "@/app/assessments/[assessmentId]/page";
import AssessmentAttemptsPage from "@/app/assessments/[assessmentId]/attempts/page";
import EditAssessmentPage from "@/app/assessments/[assessmentId]/edit/page";
import AttemptResultPage from "@/app/assessments/[assessmentId]/results/[attemptId]/page";
import TakeAssessmentPage from "@/app/assessments/[assessmentId]/take/page";
import NewAssessmentPage from "@/app/assessments/course/[courseId]/new/page";
import AssessmentsPage from "@/app/assessments/page";
import { setViewAs } from "@/services/assessment-session";
import {
    mockAssessmentAttempts,
    mockGetAssessment,
    mockMyAttempts,
    mockStartAttempt,
    mockSubmitAttempt,
    resetAssessmentMocks,
} from "@/services/mocks/assessments.mock";

const push = jest.fn();
const TRAINER = { userId: 5, role: "TRAINER" } as const;
const LEARNER = { userId: 7, role: "LEARNER" } as const;

/** Learner 7 starts and submits one attempt (all right = pass, nothing answered = fail). */
function takeAttempt(id: number, allCorrect: boolean) {
    const started = mockStartAttempt(LEARNER, id);
    const answers = allCorrect
        ? mockGetAssessment(TRAINER, id).questions
            .map((q) => ({ questionId: q.id, selectedOptionId: q.options.find((o) => o.correct)!.id }))
        : [];
    return mockSubmitAttempt(LEARNER, started.attemptId, { answers });
}

jest.mock("next/navigation", () => ({
    useParams: jest.fn(),
    useRouter: () => ({ push }),
}));

function params(values: Record<string, string>) {
    jest.mocked(useParams).mockReturnValue(values);
}

function user() {
    return userEvent.setup({ advanceTimers: jest.advanceTimersByTime });
}

beforeEach(() => {
    jest.useFakeTimers();
    jest.setSystemTime(new Date("2026-12-03T10:00:00Z"));
    process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    localStorage.clear();
    setViewAs("TRAINER");
    resetAssessmentMocks();
    push.mockReset();
});

afterEach(() => {
    jest.useRealTimers();
});

describe("/assessments", () => {
    test("has the View as toggle, a course picker and the course's quizzes", async () => {
        const u = user();
        render(<AssessmentsPage />);

        expect(screen.getByRole("heading", { name: "Assessments" })).toBeInTheDocument();
        expect(screen.getByRole("button", { name: "Trainer" })).toBeInTheDocument();
        expect(await screen.findAllByRole("article")).toHaveLength(5);

        await u.selectOptions(screen.getByLabelText("Course"), "Spring Boot REST APIs");

        expect(await screen.findByText("REST Basics")).toBeInTheDocument();
    });
});

describe("/assessments/course/[courseId]/new", () => {
    test("creating a quiz goes to its page", async () => {
        const u = user();
        params({ courseId: "1" });
        render(<NewAssessmentPage />);

        await u.type(screen.getByLabelText("Title"), "Brand New Quiz");
        const q1 = screen.getByRole("group", { name: "Question 1" });
        await u.type(within(q1).getByLabelText("Prompt"), "1 + 1 = ?");
        await u.type(within(q1).getByLabelText("Option 1"), "2");
        await u.type(within(q1).getByLabelText("Option 2"), "3");
        await u.click(within(q1).getByRole("radio", { name: "Option 1 is correct" }));
        await u.click(screen.getByRole("button", { name: "Create quiz" }));

        expect(push).toHaveBeenCalledWith(expect.stringMatching(/^\/assessments\/\d+$/));
    });
});

describe("/assessments/[assessmentId]", () => {
    test("shows the quiz", async () => {
        params({ assessmentId: "101" });
        render(<AssessmentDetailPage />);
        expect(await screen.findByRole("heading", { name: "Java Basics Quiz" })).toBeInTheDocument();
        expect(screen.getByRole("link", { name: "All quizzes" })).toHaveAttribute("href", "/assessments");
    });

    test("after a delete it goes back to the list", async () => {
        const u = user();
        params({ assessmentId: "102" });
        render(<AssessmentDetailPage />);
        await screen.findByRole("heading", { name: "OOP Concepts" });

        await u.click(screen.getByRole("button", { name: "Delete" }));
        await u.click(screen.getByRole("button", { name: "Yes, delete" }));

        expect(push).toHaveBeenCalledWith("/assessments");
    });

    test("an id that is not a number is reported, not sent to the API", () => {
        params({ assessmentId: "abc" });
        render(<AssessmentDetailPage />);
        expect(screen.getByRole("alert")).toHaveTextContent("Invalid quiz link.");
    });
});

describe("/assessments/[assessmentId]/edit", () => {
    test("a draft is loaded into the builder; saving goes back to the quiz", async () => {
        const u = user();
        params({ assessmentId: "102" });
        render(<EditAssessmentPage />);

        expect(await screen.findByLabelText("Title")).toHaveValue("OOP Concepts");
        await u.click(screen.getByRole("button", { name: "Save changes" }));

        expect(push).toHaveBeenCalledWith("/assessments/102");
    });

    test("a published quiz cannot be edited", async () => {
        params({ assessmentId: "101" });
        render(<EditAssessmentPage />);
        expect(await screen.findByText("Only draft quizzes can be edited.")).toBeInTheDocument();
        expect(screen.queryByLabelText("Title")).not.toBeInTheDocument();
    });
});

describe("/assessments/[assessmentId]/take", () => {
    test("starts the attempt", async () => {
        setViewAs("LEARNER");
        params({ assessmentId: "101" });
        render(<TakeAssessmentPage />);
        expect(await screen.findByText("Attempt 1 of 3")).toBeInTheDocument();
    });
});

describe("/assessments/[assessmentId]/attempts", () => {
    test("shows the trainer's table", async () => {
        params({ assessmentId: "101" });
        render(<AssessmentAttemptsPage />);
        expect(await screen.findByText("Page 1 of 1")).toBeInTheDocument();
    });
});

describe("/assessments/[assessmentId]/results/[attemptId]", () => {
    test("shows one attempt's result with the quiz's questions", async () => {
        setViewAs("LEARNER");
        const [attempt] = mockMyAttempts({ userId: 7, role: "LEARNER" }, 103);
        params({ assessmentId: "103", attemptId: String(attempt.attemptId) });
        render(<AttemptResultPage />);

        expect(await screen.findByText("50%")).toBeInTheDocument();
        expect(screen.getByRole("listitem", { name: "Question 1" })).toBeInTheDocument();
    });

    test.each<[string, boolean]>([
        ["Failed", false],
        ["Passed", true],
    ])("after a %s attempt with attempts left: a Reattempt link and 'X of Y attempts used'", async (badge, allCorrect) => {
        setViewAs("LEARNER");
        const result = takeAttempt(101, allCorrect);
        params({ assessmentId: "101", attemptId: String(result.attemptId) });
        render(<AttemptResultPage />);

        expect(await screen.findByText(badge)).toBeInTheDocument();
        expect(await screen.findByRole("link", { name: "Reattempt" })).toHaveAttribute("href", "/assessments/101/take");
        expect(screen.getByText("1 of 3 attempts used")).toBeInTheDocument();
    });

    test("no attempts left: shows the count, no Reattempt", async () => {
        setViewAs("LEARNER");
        const [attempt] = mockMyAttempts(LEARNER, 105);   // seed: the only attempt allowed, already used
        params({ assessmentId: "105", attemptId: String(attempt.attemptId) });
        render(<AttemptResultPage />);

        expect(await screen.findByText("1 of 1 attempts used")).toBeInTheDocument();
        expect(screen.getByText("No attempts left")).toBeInTheDocument();
        expect(screen.queryByRole("link", { name: "Reattempt" })).not.toBeInTheDocument();
    });

    test("quiz not PUBLISHED (closed): no Reattempt even with attempts left", async () => {
        setViewAs("LEARNER");
        const [attempt] = mockMyAttempts(LEARNER, 103);
        params({ assessmentId: "103", attemptId: String(attempt.attemptId) });
        render(<AttemptResultPage />);

        expect(await screen.findByText(/of \d+ attempts used/)).toBeInTheDocument();
        expect(screen.getByText("This quiz is closed.")).toBeInTheDocument();
        expect(screen.queryByRole("link", { name: "Reattempt" })).not.toBeInTheDocument();
    });

    test("a trainer viewing a learner's result: no Reattempt and no count", async () => {
        const [attempt] = mockAssessmentAttempts(TRAINER, 101, 0, 20).content;   // learner 8's attempt
        params({ assessmentId: "101", attemptId: String(attempt.attemptId) });
        render(<AttemptResultPage />);

        expect(await screen.findByRole("listitem", { name: "Question 1" })).toBeInTheDocument();
        expect(screen.queryByRole("link", { name: "Reattempt" })).not.toBeInTheDocument();
        expect(screen.queryByText(/attempts used/)).not.toBeInTheDocument();
    });

    test("an unknown attempt shows not found", async () => {
        setViewAs("LEARNER");
        params({ assessmentId: "101", attemptId: "999999" });
        render(<AttemptResultPage />);
        expect(await screen.findByRole("alert")).toHaveTextContent("Attempt 999999 was not found.");
    });
});
