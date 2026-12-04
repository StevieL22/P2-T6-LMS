import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import AttemptResultView from "@/components/molecules/AttemptResultView/AttemptResultView";
import QuizBuilderForm from "@/components/organisms/QuizBuilderForm/QuizBuilderForm";
import TakeQuiz from "@/components/organisms/TakeQuiz/TakeQuiz";
import api from "@/services/api";
import { runSamples } from "@/services/assessment-service";
import { setAuthToken, setViewAs } from "@/services/assessment-session";
import {
    MockApiError,
    mockCreateAssessment,
    mockGetAssessment,
    mockRunSamples,
    mockStartAttempt,
    mockSubmitAttempt,
    resetAssessmentMocks,
} from "@/services/mocks/assessments.mock";
import type { Assessment, AttemptResult, CreateAssessmentRequest, CurrentUser, QuestionRequest } from "@/types/assessment";

// CODING questions (Task C). Mock seed: quiz 202 "Java Coding Practice" in course 2 (trainer 5, learner 7 enrolled):
//   Q1 CODING "Greeting" (5 points, Java): read a name, print "Hello, <name>".
//      Test cases: "Ada" -> "Hello, Ada" (SAMPLE), "Linus" and "Grace" (HIDDEN).
//   Q2 SINGLE_CHOICE (1 point): "Which Scanner method reads a whole line?" -> nextLine.
// Mock mode can't run Java, so its runner is a stand-in: unbalanced braces = compile error,
// code identical to the starter code = every test fails, any other code = every test passes.

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn(), put: jest.fn(), patch: jest.fn(), delete: jest.fn() },
}));

const TRAINER: CurrentUser = { userId: 5, role: "TRAINER" };
const LEARNER: CurrentUser = { userId: 7, role: "LEARNER" };

const SOLUTION = [
    "import java.util.Scanner;",
    "public class Main {",
    "    public static void main(String[] args) {",
    "        System.out.println(\"Hello, \" + new Scanner(System.in).nextLine());",
    "    }",
    "}",
].join("\n");

beforeEach(() => {
    jest.clearAllMocks();
    localStorage.clear();
    process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    resetAssessmentMocks();
});

function codingQuestionOf(assessment: Assessment) {
    return assessment.questions.find((q) => q.type === "CODING")!;
}

// ====================================================================== mock data + rules

describe("mock: what each role sees of a CODING question", () => {
    test("learners get the samples and only a COUNT of hidden tests", () => {
        const question = codingQuestionOf(mockGetAssessment(LEARNER, 202));

        expect(question).toMatchObject({ language: "JAVA", hiddenTestCount: 2, options: [] });
        expect(question.starterCode).toContain("public class Main");
        expect(question.sampleTests).toEqual([{ input: "Ada", expectedOutput: "Hello, Ada" }]);
        expect(question).not.toHaveProperty("testCases");
        expect(JSON.stringify(mockGetAssessment(LEARNER, 202))).not.toMatch(/Linus|Grace/);
    });

    test("the course's trainer gets every test case, marked sample or hidden", () => {
        const question = codingQuestionOf(mockGetAssessment(TRAINER, 202));

        expect(question.testCases).toEqual([
            { input: "Ada", expectedOutput: "Hello, Ada", sample: true },
            { input: "Linus", expectedOutput: "Hello, Linus", sample: false },
            { input: "Grace", expectedOutput: "Hello, Grace", sample: false },
        ]);
        expect(question).not.toHaveProperty("sampleTests");
    });
});

describe("mock: run samples", () => {
    function started() {
        const attempt = mockStartAttempt(LEARNER, 202);
        return { attempt, question: codingQuestionOf(attempt.assessment) };
    }

    test("the untouched starter code fails the sample; a solution passes it", () => {
        const { attempt, question } = started();

        const before = mockRunSamples(LEARNER, attempt.attemptId, question.id, { code: question.starterCode! });
        expect(before.compiled).toBe(true);
        expect(before.results).toEqual([expect.objectContaining({
            number: 1, input: "Ada", expectedOutput: "Hello, Ada", passed: false })]);

        const after = mockRunSamples(LEARNER, attempt.attemptId, question.id, { code: SOLUTION });
        expect(after.results[0]).toMatchObject({ passed: true, actualOutput: "Hello, Ada", outcome: "OK" });
    });

    test("code that doesn't compile gives a compile error and no results", () => {
        const { attempt, question } = started();

        const result = mockRunSamples(LEARNER, attempt.attemptId, question.id, { code: "public class Main {" });

        expect(result.compiled).toBe(false);
        expect(result.compileError).toMatch(/error/);
        expect(result.results).toEqual([]);
    });

    test("only for the learner's own open attempt, and only CODING questions", () => {
        const { attempt } = started();
        const choice = attempt.assessment.questions.find((q) => q.type !== "CODING")!;

        expect(() => mockRunSamples(LEARNER, attempt.attemptId, choice.id, { code: SOLUTION }))
            .toThrow(expect.objectContaining({ code: "INVALID_ANSWER", message: expect.stringMatching(/not a coding question/) }));
        expect(() => mockRunSamples(TRAINER, attempt.attemptId, choice.id, { code: SOLUTION }))
            .toThrow(expect.objectContaining({ status: 403, code: "ACCESS_DENIED" }));
        expect(() => mockRunSamples({ userId: 8, role: "LEARNER" }, attempt.attemptId, choice.id, { code: SOLUTION }))
            .toThrow(expect.objectContaining({ code: "NOT_ATTEMPT_OWNER" }));
    });
});

describe("mock: submitting code", () => {
    test("ALL tests run: points = question points * passed / total; the result has counts only", () => {
        const attempt = mockStartAttempt(LEARNER, 202);
        const [coding, choice] = attempt.assessment.questions;
        const right = choice.options.find((o) => o.text === "nextLine()")!;

        const result = mockSubmitAttempt(LEARNER, attempt.attemptId, { answers: [
            { questionId: coding.id, code: SOLUTION },
            { questionId: choice.id, selectedOptionId: right.id },
        ] });

        expect(result.answers[0]).toEqual({ questionId: coding.id, selectedOptionId: null, correct: true,
            pointsAwarded: 5, code: SOLUTION, testsPassed: 3, testsTotal: 3 });
        expect(result).toMatchObject({ earnedPoints: 6, totalPoints: 6, score: 100, passed: true });
        expect(JSON.stringify(result)).not.toMatch(/Linus|Grace/);
    });

    test("the starter code passes nothing and scores 0 for that question", () => {
        const attempt = mockStartAttempt(LEARNER, 202);
        const coding = codingQuestionOf(attempt.assessment);

        const result = mockSubmitAttempt(LEARNER, attempt.attemptId,
            { answers: [{ questionId: coding.id, code: coding.starterCode! }] });

        expect(result.answers[0]).toMatchObject({ correct: false, pointsAwarded: 0, testsPassed: 0, testsTotal: 3 });
    });

    test("a coding answer needs code, a choice answer needs an option", () => {
        const attempt = mockStartAttempt(LEARNER, 202);
        const [coding, choice] = attempt.assessment.questions;

        expect(() => mockSubmitAttempt(LEARNER, attempt.attemptId,
            { answers: [{ questionId: coding.id, selectedOptionId: choice.options[0].id }] }))
            .toThrow(expect.objectContaining({ code: "INVALID_ANSWER" }));
        expect(() => mockSubmitAttempt(LEARNER, attempt.attemptId,
            { answers: [{ questionId: choice.id, code: SOLUTION }] }))
            .toThrow(expect.objectContaining({ code: "INVALID_ANSWER" }));
    });
});

describe("mock: creating CODING questions (same rules as the backend)", () => {
    const coding = (change: Partial<QuestionRequest> = {}): QuestionRequest => ({
        prompt: "Print the sum of two numbers", type: "CODING", points: 4, options: [], language: "JAVA",
        starterCode: "public class Main {}", testCases: [
            { input: "1 2", expectedOutput: "3", sample: true },
            { input: "5 5", expectedOutput: "10", sample: false },
        ], ...change,
    });
    const quiz = (question: QuestionRequest): CreateAssessmentRequest => ({
        title: "Sums", description: null, passingScore: 50, maxAttempts: 1, timeLimitMinutes: null, dueAt: null,
        questions: [question],
    });

    test("a valid coding question is saved with its test cases", () => {
        const created = mockCreateAssessment(TRAINER, 1, quiz(coding()));

        expect(created.questions[0]).toMatchObject({ type: "CODING", language: "JAVA", options: [],
            testCases: [{ input: "1 2", expectedOutput: "3", sample: true }, { input: "5 5", expectedOutput: "10", sample: false }] });
    });

    test.each([
        ["no test cases", coding({ testCases: [] }), /test case/],
        ["no sample", coding({ testCases: [{ input: "1 2", expectedOutput: "3", sample: false }] }), /sample/],
        ["no language", coding({ language: null }), /language/],
        ["options on a coding question", coding({ options: [{ text: "A", correct: true }, { text: "B", correct: false }] }), /options/],
    ])("refused: %s", (_name, question, message) => {
        expect(() => mockCreateAssessment(TRAINER, 1, quiz(question)))
            .toThrow(expect.objectContaining({ code: "INVALID_QUESTION", message: expect.stringMatching(message) }));
    });

    test("MockApiError is what it throws", () => {
        expect(() => mockCreateAssessment(TRAINER, 1, quiz(coding({ testCases: [] })))).toThrow(MockApiError);
    });
});

// ====================================================================== service (real API path)

describe("service: runSamples", () => {
    test("posts the code to the backend's run endpoint with the token", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        setAuthToken("test.token");
        jest.mocked(api).post.mockResolvedValue({ data: "RAN" });

        await expect(runSamples(900, 12, "class Main {}")).resolves.toBe("RAN");

        expect(api.post).toHaveBeenCalledWith("/api/v1/attempts/900/questions/12/run", { code: "class Main {}" },
            { headers: { Authorization: "Bearer test.token" } });
    });

    test("mock mode runs the mock as the current learner", async () => {
        setViewAs("LEARNER");
        const attempt = mockStartAttempt(LEARNER, 202);
        const coding = codingQuestionOf(attempt.assessment);

        const result = await runSamples(attempt.attemptId, coding.id, SOLUTION);

        expect(result.results[0].passed).toBe(true);
        expect(api.post).not.toHaveBeenCalled();
    });
});

// ====================================================================== trainer: quiz builder

describe("QuizBuilderForm - CODING questions", () => {
    function q1() {
        return screen.getByRole("group", { name: "Question 1" });
    }

    async function makeCoding(u: ReturnType<typeof userEvent.setup>) {
        await u.type(screen.getByLabelText("Title"), "Java Coding");
        await u.type(within(q1()).getByLabelText("Prompt"), "Print Hello, <name>");
        await u.selectOptions(within(q1()).getByLabelText("Type"), "CODING");
    }

    test("choosing Coding swaps the options for starter code and test cases", async () => {
        const u = userEvent.setup();
        render(<QuizBuilderForm submitLabel="Create quiz" onSubmit={jest.fn<Promise<void>, [CreateAssessmentRequest]>()} />);

        await makeCoding(u);

        expect(within(q1()).queryByLabelText("Option 1")).not.toBeInTheDocument();
        expect(within(q1()).getByLabelText("Starter code")).toBeInTheDocument();
        const testCase = within(q1()).getByRole("group", { name: "Test case 1" });
        expect(within(testCase).getByLabelText("Input")).toBeInTheDocument();
        expect(within(testCase).getByLabelText("Expected output")).toBeInTheDocument();
        expect(within(testCase).getByRole("checkbox", { name: "Sample (shown to learners)" })).toBeChecked();
    });

    test("sends language, starter code and every test case (sample or hidden)", async () => {
        const u = userEvent.setup();
        const onSubmit = jest.fn<Promise<void>, [CreateAssessmentRequest]>().mockResolvedValue(undefined);
        render(<QuizBuilderForm submitLabel="Create quiz" onSubmit={onSubmit} />);
        await makeCoding(u);

        await u.click(within(q1()).getByLabelText("Starter code"));
        await u.paste("public class Main {}");
        const first = within(q1()).getByRole("group", { name: "Test case 1" });
        await u.type(within(first).getByLabelText("Input"), "Ada");
        await u.type(within(first).getByLabelText("Expected output"), "Hello, Ada");
        await u.click(within(q1()).getByRole("button", { name: "Add test case" }));
        const second = within(q1()).getByRole("group", { name: "Test case 2" });
        expect(within(second).getByRole("checkbox", { name: "Sample (shown to learners)" })).not.toBeChecked();
        await u.type(within(second).getByLabelText("Input"), "Linus");
        await u.type(within(second).getByLabelText("Expected output"), "Hello, Linus");
        await u.click(screen.getByRole("button", { name: "Create quiz" }));

        expect(onSubmit).toHaveBeenCalledTimes(1);
        expect(onSubmit.mock.calls[0][0].questions[0]).toEqual({
            prompt: "Print Hello, <name>", type: "CODING", points: 1, options: [], language: "JAVA",
            starterCode: "public class Main {}",
            testCases: [
                { input: "Ada", expectedOutput: "Hello, Ada", sample: true },
                { input: "Linus", expectedOutput: "Hello, Linus", sample: false },
            ],
        });
    });

    test("checks the coding rules before sending", async () => {
        const u = userEvent.setup();
        const onSubmit = jest.fn<Promise<void>, [CreateAssessmentRequest]>();
        render(<QuizBuilderForm submitLabel="Create quiz" onSubmit={onSubmit} />);
        await makeCoding(u);

        await u.click(within(q1()).getByRole("checkbox", { name: "Sample (shown to learners)" }));
        await u.click(screen.getByRole("button", { name: "Create quiz" }));

        const alert = screen.getByRole("alert");
        expect(alert).toHaveTextContent("Question 1: every test case needs an expected output.");
        expect(alert).toHaveTextContent("Question 1: mark at least one test case as a sample.");
        expect(alert).not.toHaveTextContent("mark the correct option");
        expect(onSubmit).not.toHaveBeenCalled();
    });

    test("editing a draft fills in its coding question", () => {
        const draft = mockGetAssessment(TRAINER, 202);
        render(<QuizBuilderForm initial={draft} submitLabel="Save" onSubmit={jest.fn<Promise<void>, [CreateAssessmentRequest]>()} />);

        expect(within(q1()).getByLabelText("Type")).toHaveValue("CODING");
        expect(within(q1()).getByLabelText("Starter code")).toHaveValue(codingQuestionOf(draft).starterCode);
        const hidden = within(q1()).getByRole("group", { name: "Test case 2" });
        expect(within(hidden).getByLabelText("Input")).toHaveValue("Linus");
        expect(within(hidden).getByRole("checkbox", { name: "Sample (shown to learners)" })).not.toBeChecked();
    });
});

// ====================================================================== learner: take the quiz + results

describe("TakeQuiz - CODING questions", () => {
    beforeEach(() => setViewAs("LEARNER"));

    async function openQuiz() {
        render(<TakeQuiz assessmentId={202} />);
        return screen.findByRole("group", { name: /^1\. Greeting/ });
    }

    test("shows the code box with the starter code, the samples, and how many hidden tests there are", async () => {
        const question = await openQuiz();

        expect(within(question).getByLabelText("Your code")).toHaveValue(
            codingQuestionOf(mockGetAssessment(TRAINER, 202)).starterCode);
        expect(within(question).getByText("Java")).toBeInTheDocument();
        expect(within(question).getByText("Ada")).toBeInTheDocument();
        expect(within(question).getByText("Hello, Ada")).toBeInTheDocument();
        expect(within(question).getByText("2 hidden tests also run when you submit.")).toBeInTheDocument();
        expect(screen.queryByText(/Linus|Grace/)).not.toBeInTheDocument();
    });

    test("Run samples shows pass/fail per sample, before submitting", async () => {
        const u = userEvent.setup();
        const question = await openQuiz();

        await u.click(within(question).getByRole("button", { name: "Run samples" }));
        expect(await within(question).findByText("Sample 1: Failed")).toBeInTheDocument();

        const box = within(question).getByLabelText("Your code");
        await u.clear(box);
        await u.click(box);
        await u.paste(SOLUTION);
        await u.click(within(question).getByRole("button", { name: "Run samples" }));
        expect(await within(question).findByText("Sample 1: Passed")).toBeInTheDocument();
    });

    test("a compile error is shown", async () => {
        const u = userEvent.setup();
        const question = await openQuiz();

        const box = within(question).getByLabelText("Your code");
        await u.clear(box);
        await u.click(box);
        await u.paste("public class Main {");
        await u.click(within(question).getByRole("button", { name: "Run samples" }));

        expect(await within(question).findByText("Compile error")).toBeInTheDocument();
    });

    test("submitting sends the code; the result shows tests passed, never the hidden tests", async () => {
        const u = userEvent.setup();
        const question = await openQuiz();

        const box = within(question).getByLabelText("Your code");
        await u.clear(box);
        await u.click(box);
        await u.paste(SOLUTION);
        expect(screen.getByText("1 of 2 answered")).toBeInTheDocument();
        await u.click(screen.getByRole("button", { name: "Submit answers" }));

        const result = await screen.findByRole("region", { name: "Result" });
        expect(within(result).getByText("Tests passed: 3 of 3")).toBeInTheDocument();
        expect(result).not.toHaveTextContent(/Linus|Grace/);
    });
});

describe("AttemptResultView - CODING answers", () => {
    test("shows passed counts and the learner's own code", () => {
        const result: AttemptResult = {
            attemptId: 1, assessmentId: 202, userId: 7, attemptNumber: 1, status: "SUBMITTED",
            startedAt: "2026-12-04T10:00:00.000Z", deadlineAt: null, submittedAt: "2026-12-04T10:05:00.000Z",
            score: 33, earnedPoints: 2, totalPoints: 6, passingScore: 50, passed: false,
            answers: [{ questionId: 50, selectedOptionId: null, correct: false, pointsAwarded: 1,
                code: "class Main { /* mine */ }", testsPassed: 1, testsTotal: 3 }],
        };

        render(<AttemptResultView result={result} />);

        const item = screen.getByRole("listitem", { name: "Question 1" });
        expect(within(item).getByText("Tests passed: 1 of 3")).toBeInTheDocument();
        expect(within(item).getByText("Incorrect")).toBeInTheDocument();
        expect(within(item).getByText("class Main { /* mine */ }")).toBeInTheDocument();
    });
});
