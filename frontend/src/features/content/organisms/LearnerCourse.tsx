"use client";

import { useState } from "react";
import { ActionButton } from "../atoms/ActionButton";
import { errorMessage } from "../contentApi";
import type { ContentApi } from "../contentApi";
import { LessonBody } from "../molecules/LessonBody";
import type { CourseContent, CourseProgress, ProgressStatus } from "../types";

const statusLabels: Record<ProgressStatus, string> = {
  NOT_STARTED: "Not started",
  IN_PROGRESS: "In progress",
  COMPLETED: "Completed",
};

export function LearnerCourse({ client, content, initialProgress }: {
  client: ContentApi;
  content: CourseContent;
  initialProgress: CourseProgress;
}) {
  const [progress, setProgress] = useState(initialProgress);
  const [selectedId, setSelectedId] = useState(() => {
    const inProgress = initialProgress.lessons.find((lesson) => lesson.status === "IN_PROGRESS");
    return inProgress?.lessonId ?? content.modules.find((module) => module.lessons.length > 0)?.lessons[0].id;
  });
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const selected = content.modules.flatMap((module) => module.lessons).find((lesson) => lesson.id === selectedId);

  function status(lessonId: number) {
    return progress.lessons.find((item) => item.lessonId === lessonId)?.status ?? "NOT_STARTED";
  }

  async function update(state: "IN_PROGRESS" | "COMPLETED") {
    if (!selected) return;
    setError("");
    setBusy(true);
    try {
      await client.updateProgress(selected.moduleId, selected.id, state);
      setProgress(await client.progress());
    } catch (failure) {
      setError(errorMessage(failure));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section aria-label="Course learning view">
      <div className="mb-5 rounded-xl border border-[#364260] bg-[#222b46] px-5 py-4">
        <p className="mb-2 text-sm font-semibold text-emerald-200" role="status">
          {progress.completedRequiredLessonCount} of {progress.requiredLessonCount} required lessons complete
          {progress.contentComplete && " · Course content complete"}
        </p>
        <progress className="block h-2 w-full accent-emerald-400" aria-label="Required lesson progress"
          max={Math.max(progress.requiredLessonCount, 1)}
          value={progress.requiredLessonCount === 0 ? 1 : progress.completedRequiredLessonCount} />
      </div>
      {error && <p role="alert" className="mb-3 text-rose-300">{error}</p>}
      <div className="grid gap-4 md:grid-cols-[minmax(230px,1fr)_minmax(0,2fr)]">
        <nav aria-label="Course lessons" className="space-y-3 rounded-xl border border-[#364260] bg-[#202943] p-5">
          {content.modules.map((module) => (
            <section key={module.id}>
              <h2 className="font-semibold">{module.title}</h2>
              {module.description && <p className="mb-2 text-sm text-[#b7c2e3]">{module.description}</p>}
              {module.lessons.length === 0 && <p className="text-sm">No lessons yet.</p>}
              <ul className="mt-2 space-y-1">
                {module.lessons.map((lesson) => (
                  <li key={lesson.id}>
                    <ActionButton disabled={busy} aria-current={lesson.id === selectedId ? "true" : undefined}
                      primary={lesson.id === selectedId} className="w-full text-left"
                      onClick={() => setSelectedId(lesson.id)}>
                      {lesson.title}
                      <span className="block text-xs font-normal opacity-90">
                        {lesson.required ? "Required" : "Optional"} · {statusLabels[status(lesson.id)]}
                      </span>
                    </ActionButton>
                  </li>
                ))}
              </ul>
            </section>
          ))}
          {content.modules.length === 0 && <p>No modules are available yet.</p>}
        </nav>
        {selected && (
          <article className="space-y-4 rounded-xl border border-[#364260] bg-[#202943] p-5">
            <h2 className="text-2xl font-semibold">{selected.title}</h2>
            <LessonBody lesson={selected} />
            <div className="flex flex-wrap gap-2">
              {status(selected.id) === "NOT_STARTED" && <ActionButton disabled={busy} onClick={() => update("IN_PROGRESS")}>Start lesson</ActionButton>}
              {status(selected.id) !== "COMPLETED" && <ActionButton primary disabled={busy} onClick={() => update("COMPLETED")}>Mark complete</ActionButton>}
              {status(selected.id) === "COMPLETED" && <p className="font-semibold text-emerald-200">Lesson complete</p>}
            </div>
          </article>
        )}
      </div>
    </section>
  );
}
