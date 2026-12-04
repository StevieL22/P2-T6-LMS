import { afterEach, beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { act, fireEvent, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import AssessmentDetail from "@/components/organisms/AssessmentDetail/AssessmentDetail";
import AssessmentList from "@/components/organisms/AssessmentList/AssessmentList";
import AttemptHistory from "@/components/organisms/AttemptHistory/AttemptHistory";
import AttemptsTable from "@/components/organisms/AttemptsTable/AttemptsTable";
import LifecycleActions from "@/components/organisms/LifecycleActions/LifecycleActions";
import SettingsForm from "@/components/organisms/SettingsForm/SettingsForm";
import api from "@/services/api";
import { setViewAs } from "@/services/assessment-session";
import {
    mockDeleteAssessment,
    mockGetAssessment,
    mockStartAttempt,
    mockSubmitAttempt,
    mockUpdateSettings,
    resetAssessmentMocks,
} from "@/services/mocks/assessments.mock";
import type { Assessment } from "@/types/assessment";

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn(), put: jest.fn(), patch: jest.fn(), delete: jest.fn() },
}));

const TRAINER = { userId: 5, role: "TRAINER" } as const;
const LEARNER = { userId: 7, role: "LEARNER" } as const;

beforeEach(() => {
    jest.useFakeTimers();
    jest.setSystemTime(new Date("2026-12-03T10:00:00Z"));
    process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    localStorage.clear();
    setViewAs("TRAINER");
    resetAssessmentMocks();
    jest.clearAllMocks();
});

afterEach(() => {
    jest.useRealTimers();
});

function user() {
    return userEvent.setup({ advanceTimers: jest.advanceTimersByTime });
}

function quiz(id: number): Assessment {
    return mockGetAssessment(TRAINER, id);
}

/** Learner 7 starts and submits one attempt (all right, or nothing answered = 0%). */
function takeAttempt(id: number, allCorrect: boolean) {
    const started = mockStartAttempt(LEARNER, id);
    const answers = allCorrect
        ? quiz(id).questions.map((q) => ({ questionId: q.id, selectedOptionId: q.options.find((o) => o.correct)!.id }))
        : [];
    return mockSubmitAttempt(LEARNER, started.attemptId, { answers });
}

// ====================================================================== list

describe("AssessmentList", () => {
    test("trainer: every quiz of the course with its status, and a New quiz link", async () => {
        render(<AssessmentList courseId={1} />);

        const items = await screen.findAllByRole("article");
        expect(items).toHaveLength(5);
        expect(within(items[1]).getByText("OOP Concepts")).toBeInTheDocument();
        expect(within(items[1]).getByText("Draft")).toBeInTheDocument();
        expect(screen.getByRole("link", { name: "New quiz" })).toHaveAttribute("href", "/assessments/course/1/new");
        expect(within(items[0]).getByRole("link", { name: "Java Basics Quiz" })).toHaveAttribute("href", "/assessments/101");
    });

    test("learner: only published and closed quizzes, and no New quiz link", async () => {
        setViewAs("LEARNER");
        render(<AssessmentList courseId={1} />);

        expect(await screen.findAllByRole("article")).toHaveLength(3);
        expect(screen.queryByText("OOP Concepts")).not.toBeInTheDocument();
        expect(screen.queryByRole("link", { name: "New quiz" })).not.toBeInTheDocument();
        expect(screen.getByText("Closed")).toBeInTheDocument();
    });

    test("switching View as reloads the list", async () => {
        render(<AssessmentList courseId={1} />);
        expect(await screen.findAllByRole("article")).toHaveLength(5);

        act(() => setViewAs("LEARNER"));

        expect(await screen.findAllByRole("article")).toHaveLength(3);
    });

    test("unknown course: the 404 error is shown", async () => {
        render(<AssessmentList courseId={99} />);
        expect(await screen.findByRole("alert")).toHaveTextContent("Course 99 was not found.");
    });

    test("a course without quizzes shows the empty state", async () => {
        mockDeleteAssessment(TRAINER, 201);   // course 2's two quizzes
        mockDeleteAssessment(TRAINER, 202);
        render(<AssessmentList courseId={2} />);
        expect(await screen.findByText("No quizzes yet.")).toBeInTheDocument();
    });

    test("learners get their own empty message", async () => {
        mockDeleteAssessment(TRAINER, 201);
        mockDeleteAssessment(TRAINER, 202);
        setViewAs("LEARNER");
        render(<AssessmentList courseId={2} />);
        expect(await screen.findByText("No quizzes available yet.")).toBeInTheDocument();
    });

    test("not enrolled: the API error is shown", async () => {
        setViewAs("LEARNER");
        render(<AssessmentList courseId={3} />);
        expect(await screen.findByRole("alert")).toHaveTextContent("You must be enrolled in this course.");
    });

    test("loading, then a server error with a retry", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        jest.mocked(api.get).mockRejectedValueOnce(new Error("down")).mockResolvedValueOnce({ data: [] });
        render(<AssessmentList courseId={1} />);

        expect(screen.getByRole("status")).toHaveTextContent("Loading quizzes...");
        expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong");

        await user().click(screen.getByRole("button", { name: "Try again" }));
        expect(await screen.findByText("No quizzes yet.")).toBeInTheDocument();
    });
});

// ====================================================================== detail

describe("AssessmentDetail - trainer", () => {
    test("shows the questions WITH the correct answers marked", async () => {
        render(<AssessmentDetail assessmentId={101} />);

        expect(await screen.findByRole("heading", { name: "Java Basics Quiz" })).toBeInTheDocument();
        const q1 = screen.getByRole("listitem", { name: "Question 1" });
        expect(within(q1).getByText("int")).toHaveAttribute("data-correct", "true");
        expect(screen.getByRole("link", { name: "View attempts" })).toHaveAttribute("href", "/assessments/101/attempts");
    });

    test("publishing a draft updates the status and says so", async () => {
        const u = user();
        render(<AssessmentDetail assessmentId={102} />);
        expect(await screen.findByRole("link", { name: "Edit questions" })).toHaveAttribute("href", "/assessments/102/edit");

        await u.click(screen.getByRole("button", { name: "Publish" }));

        expect(await screen.findByText("Quiz published.")).toBeInTheDocument();
        expect(screen.getByText("Published")).toBeInTheDocument();
        expect(screen.queryByRole("link", { name: "Edit questions" })).not.toBeInTheDocument();
    });

    test("an action the server refuses shows its error", async () => {
        const u = user();
        render(<AssessmentDetail assessmentId={104} />);
        await screen.findByRole("heading", { name: "Old Syntax Quiz" });

        await u.clear(screen.getByLabelText("Max attempts"));
        await u.type(screen.getByLabelText("Max attempts"), "4");
        await u.click(screen.getByRole("button", { name: "Save settings" }));

        expect(await screen.findByRole("alert")).toHaveTextContent(/ARCHIVED/);
    });

    test("saving settings", async () => {
        const u = user();
        render(<AssessmentDetail assessmentId={101} />);
        await screen.findByRole("heading", { name: "Java Basics Quiz" });

        await u.clear(screen.getByLabelText("Max attempts"));
        await u.type(screen.getByLabelText("Max attempts"), "5");
        await u.click(screen.getByRole("button", { name: "Save settings" }));

        expect(await screen.findByText("Settings saved.")).toBeInTheDocument();
        expect(quiz(101).maxAttempts).toBe(5);
    });

    test("delete asks for confirmation, then tells the page", async () => {
        const u = user();
        const onDeleted = jest.fn();
        render(<AssessmentDetail assessmentId={102} onDeleted={onDeleted} />);
        await screen.findByRole("heading", { name: "OOP Concepts" });

        await u.click(screen.getByRole("button", { name: "Delete" }));
        expect(onDeleted).not.toHaveBeenCalled();
        await u.click(screen.getByRole("button", { name: "Yes, delete" }));

        expect(onDeleted).toHaveBeenCalled();
    });

    test("unknown quiz shows not found", async () => {
        render(<AssessmentDetail assessmentId={999} />);
        expect(await screen.findByRole("alert")).toHaveTextContent("Assessment 999 was not found.");
    });
});

describe("AssessmentDetail - learner", () => {
    beforeEach(() => setViewAs("LEARNER"));

    test("an open quiz: info, a Start link, no answers, no trainer buttons", async () => {
        const { container } = render(<AssessmentDetail assessmentId={101} />);

        expect(await screen.findByRole("heading", { name: "Java Basics Quiz" })).toBeInTheDocument();
        expect(screen.getByText(/15 minutes/)).toBeInTheDocument();
        expect(screen.getByText(/Pass mark: 70%/)).toBeInTheDocument();
        expect(screen.getByRole("link", { name: "Start quiz" })).toHaveAttribute("href", "/assessments/101/take");
        expect(screen.queryByRole("button", { name: "Publish" })).not.toBeInTheDocument();
        expect(container.innerHTML).not.toMatch(/data-correct/);
        expect(await screen.findByText("You have not attempted this quiz yet.")).toBeInTheDocument();
    });

    test("a closed quiz: no Start link, says it is closed, history still visible", async () => {
        render(<AssessmentDetail assessmentId={103} />);

        expect(await screen.findByText("This quiz is closed.")).toBeInTheDocument();
        expect(screen.queryByRole("link", { name: "Start quiz" })).not.toBeInTheDocument();
        expect(await screen.findByText("50%")).toBeInTheDocument();
    });

    test("attempts left: Start link and 'X of Y attempts used'", async () => {
        takeAttempt(101, false);
        render(<AssessmentDetail assessmentId={101} />);

        expect(await screen.findByRole("link", { name: "Start quiz" })).toHaveAttribute("href", "/assessments/101/take");
        expect(screen.getByText("1 of 3 attempts used")).toBeInTheDocument();
    });

    test("bug fix: all 3 of 3 attempts used -> 'No attempts left' instead of Start", async () => {
        takeAttempt(101, false);
        takeAttempt(101, false);
        takeAttempt(101, true);
        render(<AssessmentDetail assessmentId={101} />);

        expect(await screen.findByText("No attempts left")).toBeInTheDocument();
        expect(screen.getByText("3 of 3 attempts used")).toBeInTheDocument();
        expect(screen.queryByRole("link", { name: "Start quiz" })).not.toBeInTheDocument();
    });

    test("a one-attempt quiz already taken (seed data): No attempts left", async () => {
        render(<AssessmentDetail assessmentId={105} />);

        expect(await screen.findByText("No attempts left")).toBeInTheDocument();
        expect(screen.getByText("1 of 1 attempts used")).toBeInTheDocument();
        expect(screen.queryByRole("link", { name: "Start quiz" })).not.toBeInTheDocument();
    });

    test("an attempt in progress: Resume instead of Start", async () => {
        mockStartAttempt(LEARNER, 101);
        render(<AssessmentDetail assessmentId={101} />);

        expect(await screen.findByRole("link", { name: "Resume quiz" })).toHaveAttribute("href", "/assessments/101/take");
        expect(screen.queryByRole("link", { name: "Start quiz" })).not.toBeInTheDocument();
        expect(screen.getByText("1 of 3 attempts used")).toBeInTheDocument();
    });

    test("an open attempt whose time ran out is not offered as Resume", async () => {
        mockStartAttempt(LEARNER, 101);                         // 15 min limit -> deadline 10:15
        jest.setSystemTime(new Date("2026-12-03T10:16:00Z"));   // past deadline + 30 s grace

        render(<AssessmentDetail assessmentId={101} />);

        expect(await screen.findByRole("link", { name: "Start quiz" })).toBeInTheDocument();
        expect(screen.queryByRole("link", { name: "Resume quiz" })).not.toBeInTheDocument();
    });

    test("due date passed: no Start link, says why", async () => {
        mockUpdateSettings(TRAINER, 101, { maxAttempts: 3, timeLimitMinutes: 15, dueAt: "2026-12-03T11:00:00Z" });
        jest.setSystemTime(new Date("2026-12-03T12:00:00Z"));

        render(<AssessmentDetail assessmentId={101} />);

        expect(await screen.findByText("The due date has passed.")).toBeInTheDocument();
        expect(screen.queryByRole("link", { name: "Start quiz" })).not.toBeInTheDocument();
    });
});

// ====================================================================== smaller organisms

describe("LifecycleActions offers only the allowed moves", () => {
    test.each([
        [102, ["Publish", "Delete"]],
        [101, ["Close", "Archive", "Delete"]],
        [103, ["Reopen", "Archive", "Delete"]],
        [104, ["Delete"]],
    ])("quiz %i", (id, buttons) => {
        render(<LifecycleActions assessment={quiz(id)} onAction={jest.fn()} onDelete={jest.fn()} />);
        expect(screen.getAllByRole("button").map((b) => b.textContent)).toEqual(buttons);
    });

    test("clicking calls back with the action", async () => {
        const onAction = jest.fn();
        render(<LifecycleActions assessment={quiz(101)} onAction={onAction} onDelete={jest.fn()} />);

        await user().click(screen.getByRole("button", { name: "Close" }));

        expect(onAction).toHaveBeenCalledWith("close");
    });
});

describe("SettingsForm", () => {
    test("sends max attempts, time limit (empty = none) and due date", async () => {
        const onSave = jest.fn().mockResolvedValue(undefined);
        const u = user();
        render(<SettingsForm assessment={quiz(101)} onSave={onSave} />);

        expect(screen.getByLabelText("Time limit (minutes)")).toHaveValue(15);
        await u.clear(screen.getByLabelText("Time limit (minutes)"));
        fireEvent.change(screen.getByLabelText("Due date"), { target: { value: "2026-12-31T17:00" } });
        await u.click(screen.getByRole("button", { name: "Save settings" }));

        expect(onSave).toHaveBeenCalledWith({ maxAttempts: 3, timeLimitMinutes: null,
            dueAt: new Date("2026-12-31T17:00").toISOString() });
    });

    test("checks the limits first", async () => {
        const onSave = jest.fn();
        const u = user();
        render(<SettingsForm assessment={quiz(101)} onSave={onSave} />);

        await u.clear(screen.getByLabelText("Max attempts"));
        await u.type(screen.getByLabelText("Max attempts"), "0");
        await u.click(screen.getByRole("button", { name: "Save settings" }));

        expect(screen.getByRole("alert")).toHaveTextContent("Max attempts must be 1 to 10.");
        expect(onSave).not.toHaveBeenCalled();
    });
});

describe("AttemptHistory (learner)", () => {
    test("lists my attempts with a link to each result", async () => {
        setViewAs("LEARNER");
        render(<AttemptHistory assessmentId={103} />);

        const row = await screen.findByRole("row", { name: /Attempt 1/ });
        expect(within(row).getByText("50%")).toBeInTheDocument();
        expect(within(row).getByText("Failed")).toBeInTheDocument();
        expect(within(row).getByRole("link", { name: "View result" }))
            .toHaveAttribute("href", expect.stringMatching(/^\/assessments\/103\/results\/\d+$/));
    });
});

describe("AttemptsTable (trainer)", () => {
    test("pages through every learner's attempts", async () => {
        const u = user();
        render(<AttemptsTable assessmentId={101} pageSize={1} />);

        expect(await screen.findByText("Page 1 of 2")).toBeInTheDocument();
        expect(screen.getAllByRole("row")).toHaveLength(2);   // header + 1
        expect(screen.getByRole("button", { name: "Previous" })).toBeDisabled();

        await u.click(screen.getByRole("button", { name: "Next" }));

        expect(await screen.findByText("Page 2 of 2")).toBeInTheDocument();
        expect(screen.getByRole("button", { name: "Next" })).toBeDisabled();
    });

    test("no attempts yet", async () => {
        render(<AttemptsTable assessmentId={102} />);
        expect(await screen.findByText("No attempts yet.")).toBeInTheDocument();
    });

    test("a learner gets the access error", async () => {
        setViewAs("LEARNER");
        render(<AttemptsTable assessmentId={101} />);
        expect(await screen.findByRole("alert")).toHaveTextContent("You do not have permission to do this.");
    });
});
