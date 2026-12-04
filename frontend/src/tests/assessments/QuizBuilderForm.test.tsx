import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import QuizBuilderForm from "@/components/organisms/QuizBuilderForm/QuizBuilderForm";
import { MockApiError } from "@/services/mocks/assessments.mock";
import type { Assessment, CreateAssessmentRequest } from "@/types/assessment";

let onSubmit: jest.Mock<Promise<void>, [CreateAssessmentRequest]>;

beforeEach(() => {
    onSubmit = jest.fn<Promise<void>, [CreateAssessmentRequest]>().mockResolvedValue(undefined);
});

function question(n: number) {
    return screen.getByRole("group", { name: `Question ${n}` });
}

async function fillBasics() {
    await userEvent.type(screen.getByLabelText("Title"), "Java Basics Quiz");
    await userEvent.clear(screen.getByLabelText("Passing score (%)"));
    await userEvent.type(screen.getByLabelText("Passing score (%)"), "70");
}

async function fillFirstQuestion() {
    const q1 = question(1);
    await userEvent.type(within(q1).getByLabelText("Prompt"), "Which type holds whole numbers?");
    await userEvent.type(within(q1).getByLabelText("Option 1"), "int");
    await userEvent.type(within(q1).getByLabelText("Option 2"), "String");
    await userEvent.click(within(q1).getByRole("radio", { name: "Option 1 is correct" }));
}

describe("QuizBuilderForm - create", () => {
    test("starts with one single-choice question with two options", () => {
        render(<QuizBuilderForm submitLabel="Create quiz" onSubmit={onSubmit} />);

        expect(screen.getAllByRole("group", { name: /^Question \d$/ })).toHaveLength(1);
        expect(within(question(1)).getByLabelText("Type")).toHaveValue("SINGLE_CHOICE");
        expect(within(question(1)).getAllByRole("radio")).toHaveLength(2);
    });

    test("sends a complete request with exactly one correct option", async () => {
        render(<QuizBuilderForm submitLabel="Create quiz" onSubmit={onSubmit} />);
        await fillBasics();
        await userEvent.type(screen.getByLabelText("Time limit (minutes)"), "15");
        await fillFirstQuestion();

        await userEvent.click(screen.getByRole("button", { name: "Create quiz" }));

        expect(onSubmit).toHaveBeenCalledWith({
            title: "Java Basics Quiz",
            description: null,
            passingScore: 70,
            maxAttempts: 1,
            timeLimitMinutes: 15,
            dueAt: null,
            questions: [{
                prompt: "Which type holds whole numbers?",
                type: "SINGLE_CHOICE",
                points: 1,
                options: [{ text: "int", correct: true }, { text: "String", correct: false }],
            }],
        });
    });

    test("one radio per question, so only one option can be marked correct", async () => {
        render(<QuizBuilderForm submitLabel="Create quiz" onSubmit={onSubmit} />);
        const q1 = question(1);

        await userEvent.click(within(q1).getByRole("radio", { name: "Option 1 is correct" }));
        await userEvent.click(within(q1).getByRole("radio", { name: "Option 2 is correct" }));

        expect(within(q1).getByRole("radio", { name: "Option 1 is correct" })).not.toBeChecked();
        expect(within(q1).getByRole("radio", { name: "Option 2 is correct" })).toBeChecked();
    });

    test("add and remove questions and options (2 to 6 options)", async () => {
        render(<QuizBuilderForm submitLabel="Create quiz" onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole("button", { name: "Add question" }));
        expect(screen.getAllByRole("group", { name: /^Question \d$/ })).toHaveLength(2);

        const q1 = question(1);
        for (let i = 0; i < 4; i++) {
            await userEvent.click(within(q1).getByRole("button", { name: "Add option" }));
        }
        expect(within(q1).getAllByRole("radio")).toHaveLength(6);
        expect(within(q1).getByRole("button", { name: "Add option" })).toBeDisabled();

        await userEvent.click(within(q1).getByRole("button", { name: "Remove option 6" }));
        expect(within(q1).getAllByRole("radio")).toHaveLength(5);

        await userEvent.click(within(question(2)).getByRole("button", { name: "Remove question 2" }));
        expect(screen.getAllByRole("group", { name: /^Question \d$/ })).toHaveLength(1);
    });

    test("true/false questions get fixed True and False options", async () => {
        render(<QuizBuilderForm submitLabel="Create quiz" onSubmit={onSubmit} />);
        const q1 = question(1);

        await userEvent.selectOptions(within(q1).getByLabelText("Type"), "TRUE_FALSE");

        expect(within(q1).getByLabelText("Option 1")).toHaveValue("True");
        expect(within(q1).getByLabelText("Option 2")).toHaveValue("False");
        expect(within(q1).getByLabelText("Option 1")).toHaveAttribute("readonly");
        expect(within(q1).queryByRole("button", { name: "Add option" })).not.toBeInTheDocument();
    });

    test("checks the form before sending", async () => {
        render(<QuizBuilderForm submitLabel="Create quiz" onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole("button", { name: "Create quiz" }));

        const alert = screen.getByRole("alert");
        expect(alert).toHaveTextContent("Title is required.");
        expect(alert).toHaveTextContent("Question 1: write a prompt.");
        expect(alert).toHaveTextContent("Question 1: every option needs text.");
        expect(alert).toHaveTextContent("Question 1: mark the correct option.");
        expect(onSubmit).not.toHaveBeenCalled();
    });

    test("number limits match the backend", async () => {
        render(<QuizBuilderForm submitLabel="Create quiz" onSubmit={onSubmit} />);
        await fillBasics();
        await fillFirstQuestion();
        await userEvent.clear(screen.getByLabelText("Passing score (%)"));
        await userEvent.type(screen.getByLabelText("Passing score (%)"), "101");
        await userEvent.clear(screen.getByLabelText("Max attempts"));
        await userEvent.type(screen.getByLabelText("Max attempts"), "11");
        await userEvent.type(screen.getByLabelText("Time limit (minutes)"), "601");

        await userEvent.click(screen.getByRole("button", { name: "Create quiz" }));

        const alert = screen.getByRole("alert");
        expect(alert).toHaveTextContent("Passing score must be 0 to 100.");
        expect(alert).toHaveTextContent("Max attempts must be 1 to 10.");
        expect(alert).toHaveTextContent("Time limit must be 1 to 600 minutes.");
        expect(onSubmit).not.toHaveBeenCalled();
    });

    test("shows the server's error, field errors included", async () => {
        onSubmit.mockRejectedValue(new MockApiError(403, "NOT_COURSE_OWNER",
            "Only the course's trainer or an admin can do this."));
        render(<QuizBuilderForm submitLabel="Create quiz" onSubmit={onSubmit} />);
        await fillBasics();
        await fillFirstQuestion();

        await userEvent.click(screen.getByRole("button", { name: "Create quiz" }));

        expect(await screen.findByRole("alert")).toHaveTextContent("Only the course's trainer or an admin can do this.");
        expect(screen.getByRole("button", { name: "Create quiz" })).toBeEnabled();
    });
});

describe("QuizBuilderForm - edit a draft", () => {
    const draft: Assessment = {
        id: 102, courseId: 1, title: "OOP Concepts", description: "Week 2", passingScore: 60, maxAttempts: 2,
        timeLimitMinutes: 20, dueAt: null, status: "DRAFT", acceptingAttempts: false, totalPoints: 1, publishedAt: null,
        questions: [{ id: 1, prompt: "Java supports multiple inheritance of classes.", type: "TRUE_FALSE", points: 1,
            position: 1, options: [{ id: 1, text: "True", position: 1, correct: false },
                { id: 2, text: "False", position: 2, correct: true }] }],
    };

    test("is filled in from the quiz and sends the edited version", async () => {
        render(<QuizBuilderForm initial={draft} submitLabel="Save changes" onSubmit={onSubmit} />);

        expect(screen.getByLabelText("Title")).toHaveValue("OOP Concepts");
        expect(within(question(1)).getByRole("radio", { name: "Option 2 is correct" })).toBeChecked();

        await userEvent.clear(screen.getByLabelText("Title"));
        await userEvent.type(screen.getByLabelText("Title"), "OOP v2");
        await userEvent.click(screen.getByRole("button", { name: "Save changes" }));

        expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({
            title: "OOP v2",
            description: "Week 2",
            passingScore: 60,
            maxAttempts: 2,
            timeLimitMinutes: 20,
            questions: [expect.objectContaining({ type: "TRUE_FALSE",
                options: [{ text: "True", correct: false }, { text: "False", correct: true }] })],
        }));
    });
});
