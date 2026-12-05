import { expect, test } from "@jest/globals";
import { applySavedLesson, completionPercentage, learningAction } from "../features/content/progress";
import type { CourseProgress, LessonProgress } from "../features/content/types";

const starting: CourseProgress = {
  courseId: 42,
  completedRequiredLessonCount: 0,
  requiredLessonCount: 2,
  contentComplete: false,
  lessons: [],
};

const completed: LessonProgress = {
  lessonId: 9, status: "COMPLETED", startedAt: null, completedAt: null,
};

test("completion uses the API's required counts and stays below 100 until finished", () => {
  expect(completionPercentage(starting)).toBe(0);
  expect(completionPercentage({ ...starting, requiredLessonCount: 200, completedRequiredLessonCount: 199 })).toBe(99);
  expect(completionPercentage({ ...starting, requiredLessonCount: 0, contentComplete: true })).toBe(100);
});

test("the action reflects unstarted, in-progress, and complete content", () => {
  expect(learningAction(starting)).toBe("Start Learning");
  expect(learningAction({ ...starting, lessons: [{ ...completed, status: "IN_PROGRESS" }] })).toBe("Continue Learning");
  expect(learningAction({ ...starting, requiredLessonCount: 0, contentComplete: true })).toBe("Review Course");
});

test("optional completions and retried saves leave the required count alone", () => {
  const optional = applySavedLesson(starting, completed, false);
  expect(completionPercentage(optional)).toBe(0);
  expect(learningAction(optional)).toBe("Continue Learning");
  const required = applySavedLesson(starting, completed, true);
  expect(completionPercentage(required)).toBe(50);
  expect(completionPercentage(applySavedLesson(required, completed, true))).toBe(50);
});
