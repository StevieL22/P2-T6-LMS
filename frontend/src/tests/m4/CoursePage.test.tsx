import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";

jest.mock("@/hooks/useNumericParam", () => ({ useNumericParam: () => 42 }));
jest.mock("@/hooks/useAuth", () => ({
  useCanManage: () => true,
  useIsLearner: () => false,
  useRoles: () => ["TRAINER"],
}));
jest.mock("@/services/course-service", () => ({ getCourseById: jest.fn() }));
jest.mock("@/features/enrolments/CourseEnrolments", () => ({ CourseEnrolments: () => null }));

import { CoursePage } from "@/features/enrolments/CoursePage";
import { getCourseById } from "@/services/course-service";

const mockedGetCourseById = jest.mocked(getCourseById);

beforeEach(() => {
  mockedGetCourseById.mockReset();
  mockedGetCourseById.mockResolvedValue({
    courseId: 42,
    trainerId: 9,
    category: 3,
    categoryName: "Engineering",
    courseName: "Algorithms",
    description: "Core algorithm design.",
    status: "AVAILABLE",
  });
});

describe("course details", () => {
  test("loads M2 course information and connects to M4 assessments", async () => {
    render(<CoursePage />);

    expect(await screen.findByRole("heading", { name: "Algorithms" })).toBeInTheDocument();
    expect(screen.getByText("Core algorithm design.")).toBeInTheDocument();
    expect(screen.getByText("Engineering")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "View assessments" })).toHaveAttribute(
      "href",
      "/courses/42/assessments",
    );
    expect(mockedGetCourseById).toHaveBeenCalledWith(42);
  });

  test("shows the backend course lookup error", async () => {
    mockedGetCourseById.mockRejectedValueOnce(new Error("Course not found with ID: 42"));

    render(<CoursePage />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Course not found with ID: 42");
  });
});
