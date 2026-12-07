"use client";

import Link from "next/link";
import { useState } from "react";
import { ErrorAlert, InvalidId, Loading } from "@/components/m4/Ui";
import { quiz, QuizShell } from "@/components/m4/QuizTheme";
import { useAsync } from "@/hooks/useAsync";
import { useCanManage, useIsLearner } from "@/hooks/useAuth";
import { useNumericParam } from "@/hooks/useNumericParam";
import { getCourseAssessments, publishAssessment, toM4ApiError } from "@/services/m4Api";
import type { M4ApiError } from "@/services/m4Errors";

const STATUS_STYLE: Record<string, { stripe: string; label: string; pill: string }> = {
  PUBLISHED: { stripe: "bg-success", label: "Live", pill: "bg-success-soft text-success" },
  DRAFT: { stripe: "bg-warning", label: "Draft", pill: "bg-warning-soft text-warning" },
  ARCHIVED: { stripe: "bg-muted", label: "Archived", pill: "bg-surface-subtle text-muted" },
};

/** /courses/[courseId]/assessments — learners see published quizzes; trainers also see drafts and can publish. */
export function CourseAssessments() {
  const courseId = useNumericParam("courseId");
  const canManage = useCanManage();
  const isLearner = useIsLearner();
  const [publishError, setPublishError] = useState<M4ApiError | null>(null);
  const [publishingId, setPublishingId] = useState<number | null>(null);
  const { data, error, loading, setData } = useAsync(
    () => (Number.isNaN(courseId) ? Promise.resolve([]) : getCourseAssessments(courseId)),
    [courseId],
  );

  async function handlePublish(id: number) {
    setPublishError(null);
    setPublishingId(id);
    try {
      const updated = await publishAssessment(id);
      setData((list) => (list ?? []).map((a) => (a.id === id ? { ...a, status: updated.status } : a)));
    } catch (err) {
      setPublishError(toM4ApiError(err));
    } finally {
      setPublishingId(null);
    }
  }

  if (Number.isNaN(courseId)) {
    return <QuizShell eyebrow="Quiz Lab" title="Assessments"><InvalidId what="course" /></QuizShell>;
  }

  const live = data?.filter((a) => a.status === "PUBLISHED").length ?? 0;

  return (
    <QuizShell
      eyebrow={`Quiz Lab · Course ${courseId}`}
      title="Course assessments"
      back={{ href: `/courses/${courseId}`, label: "Course" }}
      actions={canManage && (
        <Link className={quiz.primary} href={`/courses/${courseId}/assessments/new`}>New assessment</Link>
      )}
      meta={data && data.length > 0 && (
        <p className="text-sm text-primary-soft">
          {live} live {live === 1 ? "quiz" : "quizzes"}
          {canManage && ` · ${data.length - live} not live`}
        </p>
      )}
    >
      {error && (
        <ErrorAlert error={error}>
          {error.code === "NOT_ENROLLED" && (
            <Link className="mt-2 inline-block text-primary underline" href={`/courses/${courseId}`}>
              Enrol in this course
            </Link>
          )}
        </ErrorAlert>
      )}
      {publishError && <ErrorAlert error={publishError} />}
      {loading && !data && <Loading />}
      {data && data.length === 0 && !error && (
        <div className="rounded-xl border-2 border-dashed border-border p-10 text-center text-sm text-primary">
          This course has no assessments yet.
        </div>
      )}
      <ul className="grid gap-4 md:grid-cols-2">
        {data?.map((a) => {
          const style = STATUS_STYLE[a.status] ?? STATUS_STYLE.ARCHIVED;
          return (
            <li key={a.id} className={`relative flex flex-col overflow-hidden rounded-xl bg-surface shadow-sm ring-1 ${a.status === "DRAFT" ? "ring-warning" : "ring-border"}`}>
              <span aria-hidden className={`absolute inset-y-0 left-0 w-1.5 ${style.stripe}`} />
              <div className="flex flex-1 flex-col p-5 pl-7">
                <div className="flex items-start justify-between gap-3">
                  <h2 className="font-serif text-xl font-bold text-text">{a.title}</h2>
                  {canManage && (
                    <span className={`shrink-0 rounded-full px-2.5 py-0.5 text-[11px] font-bold uppercase tracking-wider ${style.pill}`}>
                      {style.label}
                    </span>
                  )}
                </div>
                {a.description && <p className="mt-1 text-sm text-muted">{a.description}</p>}
                <dl className="mt-4 grid grid-cols-4 gap-2 text-center">
                  {[
                    ["Qs", a.questionCount],
                    ["Pass", `${a.passMarkPercent}%`],
                    ["Time", a.timeLimitMinutes ? `${a.timeLimitMinutes}m` : "∞"],
                    ["Tries", a.maxAttempts ?? "∞"],
                  ].map(([label, value]) => (
                    <div key={label} className="rounded-md bg-primary-soft py-1.5">
                      <dt className="text-[10px] font-bold uppercase tracking-wider text-primary">{label}</dt>
                      <dd className="text-sm font-bold text-text">{value}</dd>
                    </div>
                  ))}
                </dl>
                <p className="sr-only">
                  {a.questionCount} questions, pass mark {a.passMarkPercent}%,{" "}
                  {a.timeLimitMinutes ? `${a.timeLimitMinutes} minute limit` : "no time limit"},{" "}
                  {a.maxAttempts ? `${a.maxAttempts} attempts allowed` : "unlimited attempts"}
                </p>
                <div className="mt-5 flex flex-wrap gap-2">
                  {isLearner && a.status === "PUBLISHED" && (
                    <>
                      <Link className={quiz.primary} href={`/assessments/${a.id}`}>Take quiz</Link>
                      <Link className={quiz.ghost} href={`/assessments/${a.id}/attempts`}>My attempts</Link>
                    </>
                  )}
                  {canManage && (
                    <Link className={quiz.ghost} href={`/assessments/${a.id}`}>Preview with answers</Link>
                  )}
                  {canManage && a.status !== "DRAFT" && (
                    <Link className={quiz.primary} href={`/assessments/${a.id}/results`}>Results</Link>
                  )}
                  {canManage && a.status === "DRAFT" && (
                    <button
                      type="button"
                      className={quiz.primary}
                      disabled={publishingId === a.id}
                      onClick={() => handlePublish(a.id)}
                    >
                      {publishingId === a.id ? "Publishing…" : "Publish"}
                    </button>
                  )}
                </div>
              </div>
            </li>
          );
        })}
      </ul>
    </QuizShell>
  );
}
