import { afterEach, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { AxiosError } from "axios";
import { TextEncoder } from "node:util";

import ContentLandingPage from "../app/content/page";
import LearnerContentPage from "../app/learn/courses/[courseId]/page";
import TrainerContentPage from "../app/trainer/courses/[courseId]/content/page";
import api from "../services/api";

let courseId = "7";
jest.mock("next/navigation", () => ({ useParams: () => ({ courseId }) }));

afterEach(() => {
  jest.restoreAllMocks();
  delete process.env.NEXT_PUBLIC_M3_DEMO;
  courseId = "7";
});

test("landing page links to both workspaces after entering a valid course ID", async () => {
  render(<ContentLandingPage />);
  const user = userEvent.setup();
  expect(screen.queryByRole("link", { name: "Trainer editor" })).toBeNull();
  await user.type(screen.getByLabelText("Course ID"), "7");
  expect(screen.getByRole("link", { name: "Trainer editor" })).toHaveAttribute("href", "/trainer/courses/7/content");
  expect(screen.getByRole("link", { name: "Learner workspace" })).toHaveAttribute("href", "/learn/courses/7");
});

test("trainer connects using a bearer token and disconnects", async () => {
  const get = jest.spyOn(api, "get").mockResolvedValue({ data: { courseId: 7, modules: [] } });
  render(<TrainerContentPage />);
  const user = userEvent.setup();
  await user.type(screen.getByLabelText("Access token"), "sample");
  await user.click(screen.getByRole("button", { name: "Open course" }));
  expect(await screen.findByText("No modules yet. Add a module to start the curriculum.")).toBeVisible();
  expect(get).toHaveBeenCalledWith("/api/v1/courses/7/content/editor", { headers: { Authorization: "Bearer sample" } });
  await user.click(screen.getByRole("button", { name: "Disconnect" }));
  expect(screen.getByLabelText("Access token")).toHaveValue("");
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
  jest.spyOn(api, "get").mockRejectedValue(new AxiosError("Connection refused"));
  render(<LearnerContentPage />);
  const user = userEvent.setup();
  await user.type(screen.getByLabelText("Access token"), "sample");
  await user.click(screen.getByRole("button", { name: "Open course" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("content server is unreachable");
});

test("bad course IDs are rejected before requesting credentials", () => {
  courseId = "not-a-course";
  render(<LearnerContentPage />);
  expect(screen.getByRole("alert")).toHaveTextContent("Enter a valid course ID.");
  expect(screen.queryByLabelText("Access token")).toBeNull();
});
