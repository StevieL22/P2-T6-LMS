import { expect, jest, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { fireEvent, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import type { ContentApi } from "../features/content/contentApi";
import { LearnerCourse } from "../features/content/organisms/LearnerCourse";
import { TrainerEditor } from "../features/content/organisms/TrainerEditor";
import { LessonBody } from "../features/content/molecules/LessonBody";
import type { CourseContent, CourseProgress } from "../features/content/types";

const curriculum: CourseContent = {
  courseId: 1,
  modules: [
    { id: 1, courseId: 1, title: "First module", position: 1, active: true, description: "Overview",
      lessons: [{ id: 5, moduleId: 1, title: "Keyboard lesson", content: "Try the Tab key.",
        lessonType: "TEXT", position: 1, required: true, active: true,
        resources: [{ id: 4, lessonId: 5, title: "Reference", resourceType: "LINK", position: 1,
          resourceUrl: "https://example.test/" }] }] },
    { id: 2, courseId: 1, title: "Second module", position: 3, active: true, description: null, lessons: [] },
    { id: 3, courseId: 1, title: "Archived module", position: 7, active: false, description: null, lessons: [] },
  ],
};

const initialProgress: CourseProgress = {
  courseId: 1, requiredLessonCount: 1, completedRequiredLessonCount: 0, contentComplete: false,
  lessons: [{ lessonId: 5, status: "NOT_STARTED", startedAt: null, completedAt: null }],
};

function api(overrides: Partial<ContentApi> = {}): ContentApi {
  return {
    load: jest.fn<ContentApi["load"]>().mockResolvedValue(curriculum),
    progress: jest.fn<ContentApi["progress"]>().mockResolvedValue(initialProgress),
    saveModule: jest.fn<ContentApi["saveModule"]>().mockResolvedValue({} as Awaited<ReturnType<ContentApi["saveModule"]>>),
    deactivateModule: jest.fn<ContentApi["deactivateModule"]>().mockResolvedValue({} as Awaited<ReturnType<ContentApi["deactivateModule"]>>),
    reorderModules: jest.fn<ContentApi["reorderModules"]>().mockResolvedValue({} as Awaited<ReturnType<ContentApi["reorderModules"]>>),
    saveLesson: jest.fn<ContentApi["saveLesson"]>().mockResolvedValue({} as Awaited<ReturnType<ContentApi["saveLesson"]>>),
    deactivateLesson: jest.fn<ContentApi["deactivateLesson"]>().mockResolvedValue({} as Awaited<ReturnType<ContentApi["deactivateLesson"]>>),
    reorderLessons: jest.fn<ContentApi["reorderLessons"]>().mockResolvedValue({} as Awaited<ReturnType<ContentApi["reorderLessons"]>>),
    saveResource: jest.fn<ContentApi["saveResource"]>().mockResolvedValue({} as Awaited<ReturnType<ContentApi["saveResource"]>>),
    updateProgress: jest.fn<ContentApi["updateProgress"]>().mockResolvedValue(initialProgress.lessons[0]),
    ...overrides,
  };
}

test("trainer adds a module after all occupied positions and sends only active IDs when reordering", async () => {
  const client = api();
  const user = userEvent.setup();
  render(<TrainerEditor client={client} initial={curriculum} />);

  await user.click(screen.getByRole("button", { name: "Add module" }));
  expect(screen.getByLabelText("Position")).toHaveValue(8);
  await user.type(screen.getByLabelText("Title"), "Third module");
  await user.click(screen.getByRole("button", { name: "Save module" }));
  expect(await screen.findByText("Module saved.")).toBeVisible();
  expect(client.saveModule).toHaveBeenCalledWith({ title: "Third module", position: 8, description: null }, undefined);
  await user.click(screen.getByRole("button", { name: "Move Second module up" }));
  expect(await screen.findByText("Modules reordered.")).toBeVisible();
  expect(client.reorderModules).toHaveBeenCalledWith([2, 1]);
});

test("trainer edits a lesson and attaches a resource", async () => {
  const client = api();
  const user = userEvent.setup();
  render(<TrainerEditor client={client} initial={curriculum} />);

  await user.click(screen.getByRole("button", { name: "Edit lesson" }));
  await user.selectOptions(screen.getByLabelText("Lesson type"), "LINK");
  fireEvent.change(screen.getByLabelText("Lesson URL"), { target: { value: "https://example.test/lesson" } });
  await user.click(screen.getByLabelText("Required lesson"));
  await user.click(screen.getByRole("button", { name: "Save lesson" }));
  expect(await screen.findByText("Lesson saved.")).toBeVisible();
  expect(client.saveLesson).toHaveBeenCalledWith(1, {
    title: "Keyboard lesson", position: 1, content: "https://example.test/lesson", lessonType: "LINK", required: false,
  }, 5);

  await user.click(screen.getByRole("button", { name: "Add resource" }));
  await user.type(screen.getByLabelText("Title"), "Guide");
  await user.selectOptions(screen.getByLabelText("Resource type"), "DOCUMENT");
  await user.type(screen.getByLabelText("Resource URL"), "https://example.test/guide");
  await user.click(screen.getByRole("button", { name: "Save resource" }));
  expect(await screen.findByText("Resource saved.")).toBeVisible();
  expect(client.saveResource).toHaveBeenCalledWith(1, 5, {
    title: "Guide", position: 2, resourceType: "DOCUMENT", resourceUrl: "https://example.test/guide",
  }, undefined);
});

test("trainer confirms deactivation and sees the failure without losing the curriculum", async () => {
  const confirm = jest.spyOn(window, "confirm").mockReturnValue(true);
  const client = api({ deactivateModule: jest.fn<ContentApi["deactivateModule"]>().mockRejectedValue(new Error("offline")) });
  render(<TrainerEditor client={client} initial={curriculum} />);
  await userEvent.click(within(screen.getAllByRole("article")[0]).getByRole("button", { name: "Deactivate module" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong");
  expect(screen.getByRole("heading", { name: "First module" })).toBeVisible();
  confirm.mockRestore();
});

test("learner sees resources and a completed course after updating progress", async () => {
  const completed: CourseProgress = { ...initialProgress, completedRequiredLessonCount: 1, contentComplete: true,
    lessons: [{ lessonId: 5, status: "COMPLETED", startedAt: null, completedAt: null }] };
  const client = api({ progress: jest.fn<ContentApi["progress"]>().mockResolvedValue(completed) });
  render(<LearnerCourse client={client} content={curriculum} initialProgress={initialProgress} />);
  expect(screen.getByText("Try the Tab key.")).toBeVisible();
  expect(screen.getByRole("link", { name: "Reference" })).toHaveAttribute("href", "https://example.test/");
  await userEvent.click(screen.getByRole("button", { name: "Mark complete" }));
  expect(await screen.findByText("Lesson complete")).toBeVisible();
  expect(screen.getByRole("status")).toHaveTextContent("Course content complete");
  expect(client.updateProgress).toHaveBeenCalledWith(1, 5, "COMPLETED");
});

test("lesson display rejects an unsafe stored link and shows a safe video URL", () => {
  const lesson = curriculum.modules[0].lessons[0];
  const { rerender } = render(<LessonBody lesson={{ ...lesson, content: "javascript:alert(1)", lessonType: "LINK",
    resources: [{ ...lesson.resources[0], resourceUrl: "/relative" }] }} />);
  expect(screen.getByText("Lesson media is unavailable.")).toBeVisible();
  expect(screen.getByText("Reference (unavailable)")).toBeVisible();
  rerender(<LessonBody lesson={{ ...lesson, content: "https://example.test/video", lessonType: "VIDEO" }} />);
  expect(screen.getByRole("link", { name: "Open lesson video" })).toHaveAttribute("href", "https://example.test/video");
});

test("a successful edit gives a recovery message when refreshing the curriculum fails", async () => {
  const client = api({ load: jest.fn<ContentApi["load"]>().mockRejectedValue(new Error("offline")) });
  const user = userEvent.setup();
  render(<TrainerEditor client={client} initial={curriculum} />);
  await user.click(within(screen.getAllByRole("article")[0]).getByRole("button", { name: "Edit module" }));
  await user.click(screen.getByRole("button", { name: "Save module" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("Module saved. Refresh the editor");
  expect(client.saveModule).toHaveBeenCalledWith({ title: "First module", position: 1, description: "Overview" }, 1);
});

test("the editor opens and cancels a new lesson and updates existing resources", async () => {
  const client = api();
  const user = userEvent.setup();
  render(<TrainerEditor client={client} initial={curriculum} />);
  const firstModule = within(screen.getAllByRole("article")[0]);
  await user.click(firstModule.getByRole("button", { name: "Add lesson" }));
  expect(screen.getByRole("dialog", { name: "Add lesson" })).toBeVisible();
  await user.click(screen.getByRole("button", { name: "Cancel" }));
  expect(screen.queryByRole("dialog")).toBeNull();

  await user.click(firstModule.getByRole("button", { name: "Edit resource" }));
  await user.click(screen.getByRole("button", { name: "Save resource" }));
  expect(await screen.findByText("Resource saved.")).toBeVisible();
  expect(client.saveResource).toHaveBeenCalledWith(1, 5, {
    title: "Reference", position: 1, resourceType: "LINK", resourceUrl: "https://example.test/",
  }, 4);
});

test("trainer moves an optional lesson and confirms deactivation", async () => {
  const user = userEvent.setup();
  const confirm = jest.spyOn(window, "confirm").mockReturnValue(true);
  const first = curriculum.modules[0];
  const optional = { ...first.lessons[0], id: 6, title: "Optional practice", position: 2, required: false };
  const data = { ...curriculum, modules: [{ ...first, lessons: [...first.lessons, optional] }] };
  const client = api({ load: jest.fn<ContentApi["load"]>().mockResolvedValue(data) });
  render(<TrainerEditor client={client} initial={data} />);
  await user.click(screen.getByRole("button", { name: "Move Keyboard lesson down" }));
  expect(await screen.findByText("Lessons reordered.")).toBeVisible();
  expect(client.reorderLessons).toHaveBeenCalledWith(1, [6, 5]);
  const optionalSection = screen.getByRole("heading", { name: "Optional practice" }).closest("section");
  if (!optionalSection) throw new Error("Missing optional lesson section");
  await user.click(within(optionalSection).getByRole("button", { name: "Deactivate lesson" }));
  expect(await screen.findByText("Lesson deactivated.")).toBeVisible();
  expect(client.deactivateLesson).toHaveBeenCalledWith(1, 6);
  confirm.mockRestore();
});

test("learner resumes another lesson and can retry when starting fails", async () => {
  const first = curriculum.modules[0];
  const optional = { ...first.lessons[0], id: 6, title: "Optional practice", position: 2, required: false };
  const data = { ...curriculum, modules: [{ ...first, lessons: [...first.lessons, optional] }] };
  const previous = { ...initialProgress, lessons: [...initialProgress.lessons,
    { lessonId: 6, status: "IN_PROGRESS" as const, startedAt: "2026-12-03T19:00:00Z", completedAt: null }] };
  const client = api({ updateProgress: jest.fn<ContentApi["updateProgress"]>().mockRejectedValue(new Error("offline")) });
  render(<LearnerCourse client={client} content={data} initialProgress={previous} />);
  expect(screen.getByRole("button", { name: /Optional practice/ })).toHaveAttribute("aria-current", "true");
  await userEvent.click(screen.getByRole("button", { name: /Keyboard lesson/ }));
  await userEvent.click(screen.getByRole("button", { name: "Start lesson" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong");
  expect(client.updateProgress).toHaveBeenCalledWith(1, 5, "IN_PROGRESS");
  expect(screen.getByRole("button", { name: "Start lesson" })).toBeEnabled();
});

test("workspace shows saved completion while the server summary is still loading, then restores it on reopen", async () => {
  const saved = { ...initialProgress.lessons[0], status: "COMPLETED" as const };
  const finalProgress = { ...initialProgress, completedRequiredLessonCount: 1, contentComplete: true, lessons: [saved] };
  const client = api({
    updateProgress: jest.fn<ContentApi["updateProgress"]>().mockResolvedValue(saved),
    progress: jest.fn<ContentApi["progress"]>().mockImplementation(() => new Promise(() => {})),
  });
  const { unmount } = render(<LearnerCourse client={client} content={curriculum} initialProgress={initialProgress} />);
  expect(screen.getByRole("progressbar")).toHaveValue(0);
  await userEvent.click(screen.getByRole("button", { name: "Mark complete" }));
  expect(await screen.findByText(/100% complete/)).toBeVisible();
  expect(screen.getByRole("progressbar")).toHaveValue(100);

  unmount();
  render(<LearnerCourse client={client} content={curriculum} initialProgress={finalProgress} />);
  expect(screen.getByRole("progressbar")).toHaveValue(100);
  expect(screen.getByText("Lesson complete")).toBeVisible();
});
