import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

jest.mock("@/services/course-service", () => ({
  createCourse: jest.fn(),
  editCourse: jest.fn(),
  getAllCourses: jest.fn(),
  getCourseCategories: jest.fn(),
}));

import CourseForm from "@/components/courses/CourseForm";
import {
  createCourse,
  getAllCourses,
  getCourseCategories,
} from "@/services/course-service";

const mockedCreateCourse = jest.mocked(createCourse);
const mockedGetAllCourses = jest.mocked(getAllCourses);
const mockedGetCourseCategories = jest.mocked(getCourseCategories);

const props = {
  trainerId: 21,
  onCreated: jest.fn(),
  onUpdated: jest.fn(),
  onCancel: jest.fn(),
};

beforeEach(() => {
  mockedCreateCourse.mockReset();
  mockedGetAllCourses.mockReset();
  mockedGetCourseCategories.mockReset();
  props.onCreated.mockReset();
  props.onUpdated.mockReset();
  props.onCancel.mockReset();
  mockedGetCourseCategories.mockResolvedValue([
    { categoryId: 7, name: "Programming", description: "Software development." },
  ]);
  mockedGetAllCourses.mockResolvedValue([]);
  mockedCreateCourse.mockResolvedValue({
    courseId: 5,
    trainerId: 21,
    category: 7,
    categoryName: "Programming",
    courseName: "Java",
    description: "Java basics",
    status: "DRAFT",
    prerequisites: [],
  });
});

describe("course category selection", () => {
  test("loads categories and submits the selected category ID", async () => {
    const user = userEvent.setup();
    render(<CourseForm {...props} />);

    const categorySelect = await screen.findByLabelText("Category");
    await screen.findByRole("option", { name: "Programming" });
    await user.selectOptions(categorySelect, "7");
    await user.type(screen.getByLabelText("Course Name"), "Java");
    await user.type(screen.getByLabelText("Description"), "Java basics");
    await user.click(screen.getByRole("button", { name: "Create Course" }));

    expect(mockedCreateCourse).toHaveBeenCalledWith({
      courseName: "Java",
      description: "Java basics",
      status: "AVAILABLE",
      category: 7,
      trainerId: 21,
      prerequisites: [],
    });
  });

  test("submits selected prerequisite course IDs", async () => {
    mockedGetAllCourses.mockResolvedValueOnce([
      {
        courseId: 8,
        trainerId: 21,
        category: 7,
        categoryName: "Programming",
        courseName: "Java basics",
        description: "Fundamentals",
        status: "AVAILABLE",
      },
    ]);
    const user = userEvent.setup();
    render(<CourseForm {...props} />);

    await user.click(await screen.findByLabelText("Java basics"));
    await user.selectOptions(await screen.findByLabelText("Category"), "7");
    await user.type(screen.getByLabelText("Course Name"), "Advanced Java");
    await user.click(screen.getByRole("button", { name: "Create Course" }));

    expect(mockedCreateCourse).toHaveBeenCalledWith(
      expect.objectContaining({ prerequisites: [8] }),
    );
  });

  test("disables creation when the backend has no configured categories", async () => {
    mockedGetCourseCategories.mockResolvedValueOnce([]);
    render(<CourseForm {...props} />);

    expect(await screen.findByText(/No course categories are configured/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Create Course" })).toBeDisabled();
  });
});
