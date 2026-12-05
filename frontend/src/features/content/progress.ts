import type { CourseProgress, LessonProgress } from "./types";

export function completionPercentage(progress: CourseProgress): number {
  if (progress.requiredLessonCount === 0) return 100;
  return Math.floor(100 * progress.completedRequiredLessonCount / progress.requiredLessonCount);
}

export function learningAction(progress: CourseProgress): string {
  if (progress.contentComplete) return "Review Course";
  return progress.lessons.some(({ status }) => status !== "NOT_STARTED")
    ? "Continue Learning" : "Start Learning";
}

/** Reflect the saved lesson while the authoritative course summary is reloaded. */
export function applySavedLesson(progress: CourseProgress, saved: LessonProgress, required: boolean): CourseProgress {
  const previous = progress.lessons.find(({ lessonId }) => lessonId === saved.lessonId);
  const completedRequiredLessonCount = progress.completedRequiredLessonCount
    + Number(required && saved.status === "COMPLETED" && previous?.status !== "COMPLETED");
  return {
    ...progress,
    completedRequiredLessonCount,
    contentComplete: completedRequiredLessonCount >= progress.requiredLessonCount,
    lessons: previous
      ? progress.lessons.map((lesson) => lesson.lessonId === saved.lessonId ? saved : lesson)
      : [...progress.lessons, saved],
  };
}
