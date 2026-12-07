import { describe, test, expect, beforeEach } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";

process.env.NEXT_PUBLIC_M4_MOCK = "false";

jest.mock("@/services/api", () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn(), patch: jest.fn() },
}));
jest.mock("next/navigation", () => ({
  useParams: () => ({ assessmentId: "1" }),
}));

import api from "@/services/api";
import { getAssessmentAttempts } from "@/services/m4Api";
import { QuizResults, summariseByLearner } from "@/features/assessments/QuizResults";
import type { AssessmentAttemptResponse } from "@/services/m4Types";

const mocked = api as unknown as Record<"get" | "post" | "patch", jest.Mock>;

function row(over: Partial<AssessmentAttemptResponse>): AssessmentAttemptResponse {
  return {
    attemptId: 1, assessmentId: 1, learnerId: 7, learnerName: "Stephen Smith", learnerEmail: "stephen.smith@lms.local",
    attemptNumber: 1, score: 2, maxScore: 4, scorePercent: 50, passed: false, submittedAt: "2026-12-07T19:40:00Z",
    ...over,
  };
}

const ROWS = [
  row({ attemptId: 3, attemptNumber: 2, score: 4, scorePercent: 100, passed: true }),
  row({ attemptId: 2, learnerId: 8, learnerName: "Ada Lovelace", learnerEmail: "ada@lms.local", scorePercent: 25, score: 1 }),
  row({ attemptId: 1 }),
];

beforeEach(() => {
  mocked.get.mockReset();
});

describe("quiz results", () => {
  test("calls the trainer endpoint", async () => {
    mocked.get.mockResolvedValue({ data: ROWS });
    await expect(getAssessmentAttempts(1)).resolves.toHaveLength(3);
    expect(mocked.get.mock.calls[0][0]).toBe("/api/v1/assessments/1/attempts");
  });

  test("groups attempts per learner with best score and pass state", () => {
    const [ada, stephen] = summariseByLearner(ROWS);
    expect(ada.name).toBe("Ada Lovelace");
    expect(ada.passed).toBe(false);
    expect(stephen.best).toBe(100);
    expect(stephen.passed).toBe(true);
    expect(stephen.attempts.map((a) => a.attemptNumber)).toEqual([2, 1]);
  });

  test("renders each learner and links to each attempt", async () => {
    mocked.get.mockImplementation((url: unknown) =>
      Promise.resolve({
        data: String(url).endsWith("/attempts")
          ? ROWS
          : { id: 1, courseId: 1, title: "Java Basics Quiz", passMarkPercent: 70, questions: [] },
      }),
    );
    render(<QuizResults />);
    expect(await screen.findByText("Results: Java Basics Quiz")).toBeInTheDocument();
    expect(screen.getByText("Stephen Smith")).toBeInTheDocument();
    expect(screen.getByText("Ada Lovelace")).toBeInTheDocument();
    expect(screen.getAllByRole("link", { name: "View" }).map((l) => l.getAttribute("href")))
      .toEqual(expect.arrayContaining(["/attempts/1", "/attempts/2", "/attempts/3"]));
  });
});
