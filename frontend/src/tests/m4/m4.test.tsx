import { describe, test, expect, beforeEach } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

process.env.NEXT_PUBLIC_M4_MOCK = "true";

const mockPush = jest.fn();
jest.mock("next/navigation", () => ({
  useRouter: () => ({ push: mockPush }),
  useParams: () => ({}),
}));

import { EnrolButton } from "@/features/enrolments/EnrolButton";
import { validateAssessment } from "@/features/assessments/CreateAssessmentForm";
import { QuizForm, formatClock } from "@/features/assessments/QuizForm";
import { m4Mock, resetMockState } from "@/services/m4Mock";
import { getCurrentRoles, getDemoRole, parseRole, setDemoRole, toM4ApiError } from "@/services/m4Api";
import { LoginStub } from "@/features/auth/LoginStub";
import type { AssessmentResponse, CreateAssessmentRequest } from "@/services/m4Types";

beforeEach(() => {
  resetMockState();
  window.localStorage.clear();
  // Most tests act as the learner; the role tests below switch it.
  setDemoRole("LEARNER");
  mockPush.mockReset();
});

describe("EnrolButton", () => {
  test("shows the already-enrolled state when the learner is enrolled", async () => {
    render(<EnrolButton courseId={1} />);
    expect(await screen.findByText("You're already enrolled in this course.")).toBeInTheDocument();
  });

  test("enrols in a new course", async () => {
    render(<EnrolButton courseId={2} />);
    await userEvent.click(await screen.findByRole("button", { name: "Enrol in this course" }));
    expect(await screen.findByText("You're enrolled in Spring Boot Basics.")).toBeInTheDocument();
  });

  test("shows the backend's message for an unpublished course", async () => {
    render(<EnrolButton courseId={3} />);
    await userEvent.click(await screen.findByRole("button", { name: "Enrol in this course" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("not open for enrolment");
  });
});

describe("mock backend rules", () => {
  test("learners never see correct answers", async () => {
    const a = await m4Mock.getAssessment(77);
    expect(a.questions.flatMap((q) => q.options).every((o) => o.correct === null)).toBe(true);
  });

  test("scores an attempt like the design doc example", async () => {
    const r = await m4Mock.submitAttempt(77, {
      answers: [{ questionId: 901, selectedOptionId: 1 }, { questionId: 902, selectedOptionId: 5 }],
    });
    expect(r).toMatchObject({ score: 2, maxScore: 3, scorePercent: 66.67, passed: false, attemptNumber: 1 });
  });

  test("stops after max attempts with MAX_ATTEMPTS_REACHED", async () => {
    const body = { answers: [{ questionId: 901, selectedOptionId: 1 }] };
    for (let i = 0; i < 3; i++) await m4Mock.submitAttempt(77, body);
    const err = await m4Mock.submitAttempt(77, body).catch((e) => toM4ApiError(e));
    expect(err).toMatchObject({ status: 409, code: "MAX_ATTEMPTS_REACHED" });
  });

  test("publishing twice gives INVALID_STATUS_TRANSITION", async () => {
    setDemoRole("TRAINER");
    await m4Mock.publishAssessment(78);
    const err = await m4Mock.publishAssessment(78).catch((e) => toM4ApiError(e));
    expect(err).toMatchObject({ status: 409, code: "INVALID_STATUS_TRANSITION" });
  });
});

describe("quiz builder validation", () => {
  const valid: CreateAssessmentRequest = {
    title: "Quiz",
    description: "",
    passMarkPercent: 70,
    timeLimitMinutes: null,
    maxAttempts: null,
    questions: [{ text: "Q", type: "TRUE_FALSE", points: 1, options: [{ text: "True", correct: true }, { text: "False", correct: false }] }],
  };

  test("accepts a valid quiz", () => {
    expect(validateAssessment(valid)).toEqual([]);
  });

  test("needs exactly one correct option and a title", () => {
    const bad = {
      ...valid,
      title: " ",
      questions: [{ ...valid.questions[0], options: valid.questions[0].options.map((o) => ({ ...o, correct: true })) }],
    };
    expect(validateAssessment(bad)).toEqual(["Add a title.", "Question 1 needs exactly one correct option."]);
  });
});

describe("QuizForm", () => {
  const quiz: AssessmentResponse = {
    id: 77, courseId: 1, title: "Quiz", description: null, passMarkPercent: 50,
    timeLimitMinutes: null, maxAttempts: null, status: "PUBLISHED",
    questions: [
      { id: 1, text: "First?", type: "TRUE_FALSE", points: 1, order: 1, options: [{ id: 11, text: "True", order: 1, correct: null }, { id: 12, text: "False", order: 2, correct: null }] },
      { id: 2, text: "Second?", type: "TRUE_FALSE", points: 1, order: 2, options: [{ id: 21, text: "True", order: 1, correct: null }, { id: 22, text: "False", order: 2, correct: null }] },
    ],
  };

  test("warns about unanswered questions, then submits the answers given", async () => {
    const onSubmit = jest.fn();
    render(<QuizForm assessment={quiz} submitting={false} onSubmit={onSubmit} />);
    await userEvent.click(screen.getAllByLabelText("False")[0]);
    await userEvent.click(screen.getByRole("button", { name: "Submit answers" }));
    expect(screen.getByRole("alert")).toHaveTextContent("1 unanswered");
    expect(onSubmit).not.toHaveBeenCalled();
    await userEvent.click(screen.getByRole("button", { name: "Submit anyway" }));
    expect(onSubmit).toHaveBeenCalledWith({ answers: [{ questionId: 1, selectedOptionId: 12 }] });
  });

  test("formats the countdown", () => {
    expect(formatClock(905)).toBe("15:05");
  });
});

describe("demo roles (sample-data mode)", () => {
  test("ADMIN is the default and role names are read loosely", () => {
    window.localStorage.clear();
    expect(getDemoRole()).toBe("ADMIN");
    expect(getCurrentRoles()).toEqual(["ADMIN"]);
    expect(parseRole(" learner ")).toBe("LEARNER");
    expect(parseRole("ROLE_TRAINER")).toBe("TRAINER");
    expect(parseRole("eyJhbGciOi.x.y")).toBeNull();
  });

  test("typing a role on the sign-in page switches to it", async () => {
    window.localStorage.clear();
    render(<LoginStub />);
    expect(await screen.findByText("ADMIN", { selector: "strong" })).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText("Role or JWT token"), "learner");
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
    expect(getDemoRole()).toBe("LEARNER");
    expect(await screen.findByText("LEARNER", { selector: "strong" })).toBeInTheDocument();
  });

  test("an admin cannot enrol or take a quiz, but sees drafts and answers", async () => {
    setDemoRole("ADMIN");
    await expect(m4Mock.enrolInCourse(2)).rejects.toMatchObject({ status: 403, code: "NOT_A_LEARNER" });
    await expect(m4Mock.getMyAttempts(77)).rejects.toMatchObject({ code: "NOT_A_LEARNER" });
    const list = await m4Mock.getCourseAssessments(1);
    expect(list.some((a) => a.status === "DRAFT")).toBe(true);
    const a = await m4Mock.getAssessment(77);
    expect(a.questions[0].options.some((o) => o.correct === true)).toBe(true);
    expect((await m4Mock.getMyEnrolments(0, 10)).totalElements).toBe(0);
  });

  test("a learner cannot build or publish and never sees drafts", async () => {
    setDemoRole("LEARNER");
    await expect(m4Mock.publishAssessment(78)).rejects.toMatchObject({ status: 403, code: "NOT_COURSE_OWNER" });
    const list = await m4Mock.getCourseAssessments(1);
    expect(list.every((a) => a.status === "PUBLISHED")).toBe(true);
  });
});

describe("trainer sees course enrolments (sample-data mode)", () => {
  test("the trainer lists everyone on the course and can open one", async () => {
    setDemoRole("TRAINER");
    const page = await m4Mock.getCourseEnrolments(1, 0, 20);
    expect(page.totalElements).toBe(3);
    expect(page.content.map((e) => e.learnerId)).toEqual(expect.arrayContaining([9002, 9004, 9005]));
    expect((await m4Mock.getEnrolment(502)).learnerId).toBe(9004);
  });

  test("a learner cannot see the course list, only their own enrolments", async () => {
    setDemoRole("LEARNER");
    await expect(m4Mock.getCourseEnrolments(1, 0, 20)).rejects.toMatchObject({ status: 403, code: "NOT_COURSE_OWNER" });
    expect((await m4Mock.getMyEnrolments(0, 20)).content.map((e) => e.id)).toEqual([501]);
    await expect(m4Mock.getEnrolment(502)).rejects.toMatchObject({ code: "FORBIDDEN" });
  });
});
