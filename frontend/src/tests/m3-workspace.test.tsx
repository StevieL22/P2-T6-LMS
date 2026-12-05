import { afterEach, beforeEach, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { AxiosError } from "axios";
import { TextEncoder } from "node:util";

import { useAuth } from "../contexts/AuthContext";
import ContentLandingPage from "../app/content/page";
import LearnerContentPage from "../app/learn/courses/[courseId]/page";
import TrainerContentPage from "../app/trainer/courses/[courseId]/content/page";
import api, { setApiAccessToken } from "../services/api";

let courseId = "7";
jest.mock("next/navigation", () => ({
  useParams: () => ({ courseId }),
  usePathname: () => "/content",
  useRouter: () => ({ replace: jest.fn() }),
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
  delete process.env.NEXT_PUBLIC_M3_DEMO;
  setApiAccessToken(null);
  useAnonymousSession();
  courseId = "7";
});

test("landing page links to both workspaces after entering a valid course ID", async () => {
  process.env.NEXT_PUBLIC_M3_DEMO = "true";
  render(<ContentLandingPage />);
  const user = userEvent.setup();
  expect(screen.queryByRole("link", { name: "Trainer editor" })).toBeNull();
  await user.type(screen.getByLabelText("Course ID"), "7");
  expect(screen.getByRole("link", { name: "Trainer editor" })).toHaveAttribute("href", "/trainer/courses/7/content");
  expect(screen.getByRole("link", { name: "Learner workspace" })).toHaveAttribute("href", "/learn/courses/7");
});

test("authenticated learners only see their learner workspace", async () => {
  useRole("LEARNER");
  render(<ContentLandingPage />);
  const user = userEvent.setup();
  await user.type(screen.getByLabelText("Course ID"), "7");
  expect(screen.queryByRole("link", { name: "Trainer editor" })).toBeNull();
  expect(screen.getByRole("link", { name: "Learner workspace" })).toHaveAttribute("href", "/learn/courses/7");
});

test("trainer content loads through the authenticated API client", async () => {
  useRole("TRAINER");
  setApiAccessToken("sample-token");
  const get = jest.spyOn(api, "get").mockResolvedValue({ data: { courseId: 7, modules: [] } });
  render(<TrainerContentPage />);
  expect(await screen.findByText("No modules yet. Add a module to start the curriculum.")).toBeVisible();
  expect(get).toHaveBeenCalledWith("/api/v1/courses/7/content/editor", undefined);
  expect(screen.getByRole("navigation", { name: "Main navigation" })).toBeVisible();
});

test("learner opens content with the demo credentials and reads their progress", async () => {
  process.env.NEXT_PUBLIC_M3_DEMO = "true";
  const originalEncoder = globalThis.TextEncoder;
  Object.defineProperty(globalThis, "TextEncoder", { value: TextEncoder, configurable: true });
  try {
    const get = jest.spyOn(api, "get")
      .mockResolvedValueOnce({ data: { courseId: 7, modules: [] } })
      .mockResolvedValueOnce({ data: { requiredLessonCount: 0, completedRequiredLessonCount: 0, contentComplete: true, lessons: [] } });
    render(<LearnerContentPage />);
    const user = userEvent.setup();
    await user.type(screen.getByLabelText("Demo password"), "test-secret");
    await user.click(screen.getByRole("button", { name: "Open course" }));
    expect(await screen.findByText("No modules are available yet.")).toBeVisible();
    expect(get).toHaveBeenCalledWith("/api/v1/courses/7/content/progress", {
      headers: { Authorization: `Basic ${btoa("m3-learner:test-secret")}` },
    });
  } finally {
    Object.defineProperty(globalThis, "TextEncoder", { value: originalEncoder, configurable: true });
  }
});

test("workspace shows a helpful message when the API refuses the connection", async () => {
  useRole("LEARNER");
  jest.spyOn(api, "get").mockRejectedValue(new AxiosError("Connection refused"));
  render(<LearnerContentPage />);
  expect(await screen.findByRole("alert")).toHaveTextContent("content server is unreachable");
});

test("bad course IDs are rejected before requesting credentials", () => {
  useRole("LEARNER");
  courseId = "not-a-course";
  render(<LearnerContentPage />);
  expect(screen.getByRole("alert")).toHaveTextContent("Enter a valid course ID.");
  expect(screen.queryByLabelText("Demo password")).toBeNull();
});
