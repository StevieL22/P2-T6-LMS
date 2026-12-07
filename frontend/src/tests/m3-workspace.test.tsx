import { afterEach, beforeEach, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { AxiosError } from "axios";

import { useAuth } from "../contexts/AuthContext";
import MyLearningPage from "../app/(protected)/learner/learning/page";
import TrainerCoursesPage from "../app/(protected)/trainer/courses/page";
import ContentLandingPage from "../app/(protected)/content/page";
import LearnerContentPage from "../app/(protected)/learn/courses/[courseId]/page";
import TrainerContentPage from "../app/(protected)/trainer/courses/[courseId]/content/page";
import api, { setApiAccessToken } from "../services/api";

let courseId = "7";
const mockReplace = jest.fn();
jest.mock("next/navigation", () => ({
  useParams: () => ({ courseId }),
  usePathname: () => "/content",
  useRouter: () => ({ replace: mockReplace }),
}));
jest.mock("../contexts/AuthContext", () => ({ useAuth: jest.fn() }));

const mockedUseAuth = jest.mocked(useAuth);
const trainer = {
  userId: 21,
  email: "trainer@example.test",
  firstName: "Test",
  lastName: "Trainer",
  phone: null,
  active: true,
  role: "TRAINER" as const,
  createdAt: "",
  updatedAt: "",
};

function useRole(role: "ADMIN" | "TRAINER" | "LEARNER") {
  mockedUseAuth.mockReturnValue({
    user: { ...trainer, role },
    accessToken: "sample-token",
    isAuthenticated: true,
    isLoading: false,
    login: jest.fn(),
    logout: jest.fn(),
    updateUser: jest.fn(),
  });
}

function useAnonymousSession() {
  mockedUseAuth.mockReturnValue({
    user: null,
    accessToken: null,
    isAuthenticated: false,
    isLoading: false,
    login: jest.fn(),
    logout: jest.fn(),
    updateUser: jest.fn(),
  });
}

beforeEach(useAnonymousSession);

afterEach(() => {
  jest.restoreAllMocks();
  mockReplace.mockClear();
  setApiAccessToken(null);
  useAnonymousSession();
  courseId = "7";
});

const trainerCourses = [
  { courseId: 42, courseName: "Web APIs", status: "AVAILABLE" },
  { courseId: 84, courseName: "Database Design", status: "DRAFT" },
];

test("trainer Learning content lists the signed-in trainer's course IDs", async () => {
  useRole("TRAINER");
  const get = jest.spyOn(api, "get").mockResolvedValue({ data: [
    ...trainerCourses, { courseId: 99, courseName: "Archived course", status: "ARCHIVED" },
  ] });
  render(<ContentLandingPage />);
  const links = await screen.findAllByRole("link", { name: "Manage Content" });
  expect(get).toHaveBeenCalledWith("/api/courses/trainer/21");
  expect(links.map((link) => link.getAttribute("href"))).toEqual([
    "/trainer/courses/42/content", "/trainer/courses/84/content",
  ]);
  expect(screen.queryByText("Archived course")).toBeNull();
  expect(screen.queryByLabelText("Course ID")).toBeNull();
});

test("My Courses includes a Manage Content link for every course", async () => {
  useRole("TRAINER");
  jest.spyOn(api, "get").mockResolvedValue({ data: trainerCourses });
  render(<TrainerCoursesPage />);
  const links = await screen.findAllByRole("link", { name: "Manage Content" });
  expect(links.map((link) => link.getAttribute("href"))).toEqual([
    "/trainer/courses/42/content", "/trainer/courses/84/content",
  ]);
  expect(screen.getAllByRole("button", { name: "Edit Course" })).toHaveLength(2);
});

test("the old learner entry redirects to My Learning", async () => {
  useRole("LEARNER");
  render(<ContentLandingPage />);
  expect(screen.getByRole("link", { name: "My courses" })).toHaveAttribute("href", "/learner/learning");
  await waitFor(() => expect(mockReplace).toHaveBeenCalledWith("/learner/learning"));
  expect(screen.queryByLabelText("Course ID")).toBeNull();
});

test("My Learning uses the M4 contract and links only eligible enrollments", async () => {
  useRole("LEARNER");
  const get = jest.spyOn(api, "get")
    .mockResolvedValueOnce({ data: { totalPages: 2, content: [
      { courseId: 42, courseTitle: "Web APIs", courseDescription: "Build APIs with Spring.", courseStatus: "AVAILABLE", status: "ACTIVE" },
      { courseId: 43, courseTitle: "Unavailable course", status: "ACTIVE" },
      { courseId: 44, courseTitle: "Java Foundations", status: "ACTIVE" },
      { courseId: 53, courseTitle: "Cancelled course", status: "CANCELLED" },
    ] } })
    .mockResolvedValueOnce({ data: { courseId: 42, requiredLessonCount: 2, completedRequiredLessonCount: 1,
      contentComplete: false, lessons: [{ status: "COMPLETED" }] } })
    .mockRejectedValueOnce(Object.assign(new AxiosError(), { response: { status: 403 } }))
    .mockResolvedValueOnce({ data: { courseId: 44, requiredLessonCount: 2, completedRequiredLessonCount: 0,
      contentComplete: false, lessons: [{ status: "NOT_STARTED" }] } })
    .mockResolvedValueOnce({ data: { totalPages: 2, content: [
      { courseId: 84, courseTitle: "Database Design", status: "ACTIVE" },
    ] } })
    .mockResolvedValueOnce({ data: { courseId: 84, requiredLessonCount: 0, completedRequiredLessonCount: 0,
      contentComplete: true, lessons: [] } });
  render(<MyLearningPage />);
  expect(await screen.findByRole("link", { name: "Continue Learning" })).toHaveAttribute("href", "/learn/courses/42");
  expect(screen.getByText("Build APIs with Spring.")).toBeInTheDocument();
  expect(screen.getByText(/Course: AVAILABLE/)).toBeInTheDocument();
  expect(screen.getByRole("progressbar", { name: "Web APIs progress" })).toHaveValue(50);
  expect(screen.getByRole("link", { name: "Start Learning" })).toHaveAttribute("href", "/learn/courses/44");
  expect(screen.queryByText("Cancelled course")).toBeNull();
  expect(screen.queryByText("Unavailable course")).toBeNull();
  expect(get).not.toHaveBeenCalledWith("/api/v1/courses/53/content/progress", expect.anything());
  await userEvent.click(screen.getByRole("button", { name: "Next" }));
  expect(await screen.findByRole("link", { name: "Review Course" })).toHaveAttribute("href", "/learn/courses/84");
  expect(screen.getByRole("progressbar", { name: "Database Design progress" })).toHaveValue(100);
  expect(get).toHaveBeenCalledWith("/api/v1/enrolments/me", expect.objectContaining({ params: { page: 1, size: 20 } }));
});

test.each([
  [404, "M4 enrollment service is not connected"],
  [500, "Unable to load your courses from the M4 enrollment service"],
])("My Learning handles M4 status %i without inventing enrollments", async (status, message) => {
  useRole("LEARNER");
  jest.spyOn(api, "get").mockRejectedValue(Object.assign(new AxiosError(), { response: { status } }));
  render(<MyLearningPage />);
  expect(await screen.findByRole("alert")).toHaveTextContent(message);
  expect(screen.queryByRole("progressbar")).toBeNull();
});

test("trainer content loads through the authenticated API client", async () => {
  useRole("TRAINER");
  setApiAccessToken("sample-token");
  const get = jest.spyOn(api, "get").mockResolvedValue({ data: { courseId: 7, modules: [] } });
  render(<TrainerContentPage />);
  expect(await screen.findByText("No modules yet. Add a module to start the curriculum.")).toBeVisible();
  expect(get).toHaveBeenCalledWith("/api/v1/courses/7/content/editor");
  expect(screen.getByRole("navigation", { name: "Main navigation" })).toBeVisible();
});

test("signed-in learner opens course content and reads saved progress", async () => {
  useRole("LEARNER");
  const get = jest.spyOn(api, "get")
    .mockResolvedValueOnce({ data: { courseId: 7, modules: [] } })
    .mockResolvedValueOnce({ data: { courseId: 7, requiredLessonCount: 0,
      completedRequiredLessonCount: 0, contentComplete: true, lessons: [] } });
  render(<LearnerContentPage />);
  expect(await screen.findByRole("progressbar")).toHaveValue(100);
  expect(get).toHaveBeenCalledWith("/api/v1/courses/7/content");
  expect(get).toHaveBeenCalledWith("/api/v1/courses/7/content/progress", undefined);
});

test("anonymous visitors are redirected without requesting course content", async () => {
  const get = jest.spyOn(api, "get");
  render(<TrainerContentPage />);
  await waitFor(() => expect(mockReplace).toHaveBeenCalledWith("/auth"));
  expect(get).not.toHaveBeenCalled();
});

test("workspace shows a helpful message when the API refuses the connection", async () => {
  useRole("LEARNER");
  jest.spyOn(api, "get").mockRejectedValue(new AxiosError("Connection refused"));
  render(<LearnerContentPage />);
  expect(await screen.findByRole("alert")).toHaveTextContent("content server is unreachable");
});

test("bad course IDs are rejected before requesting content", () => {
  useRole("LEARNER");
  courseId = "not-a-course";
  render(<LearnerContentPage />);
  expect(screen.getByRole("alert")).toHaveTextContent("Enter a valid course ID.");
  expect(screen.queryByRole("navigation", { name: "Course lessons" })).toBeNull();
});
