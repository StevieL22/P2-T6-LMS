"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useState } from "react";
import { ErrorAlert, InvalidId, Loading } from "@/components/m4/Ui";
import { LetterChip, quiz, QuizShell, Stat } from "@/components/m4/QuizTheme";
import { useIsLearner, useRoles } from "@/hooks/useAuth";
import { useAsync } from "@/hooks/useAsync";
import { useNumericParam } from "@/hooks/useNumericParam";
import { getAssessment, getMyAttempts, submitAttempt, toM4ApiError } from "@/services/m4Api";
import type { M4ApiError } from "@/services/m4Errors";
import type { SubmitAttemptRequest } from "@/services/m4Types";
import { QuizForm } from "./QuizForm";

/** /assessments/[assessmentId] — quiz intro, then the questions, then redirect to the result. */
export function TakeAssessment() {
  const assessmentId = useNumericParam("assessmentId");
  const router = useRouter();
  const [started, setStarted] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<M4ApiError | null>(null);
  const isLearner = useIsLearner();
  const roles = useRoles();

  const { data, error, loading } = useAsync(async () => {
    if (Number.isNaN(assessmentId)) return null;
    // Only learners have attempts; trainers and admins get a read-only preview.
    const [assessment, attempts] = await Promise.all([
      getAssessment(assessmentId),
      isLearner ? getMyAttempts(assessmentId) : Promise.resolve([]),
    ]);
    return { assessment, attempts };
  }, [assessmentId, isLearner]);

  const handleSubmit = useCallback(
    async (body: SubmitAttemptRequest) => {
      setSubmitting(true);
      setSubmitError(null);
      try {
        const result = await submitAttempt(assessmentId, body);
        router.push(`/attempts/${result.attemptId}`);
      } catch (err) {
        setSubmitError(toM4ApiError(err));
        setSubmitting(false);
      }
    },
    [assessmentId, router],
  );

  if (Number.isNaN(assessmentId)) {
    return <QuizShell eyebrow="Quiz Lab" title="Assessment"><InvalidId what="assessment" /></QuizShell>;
  }
  if (loading || (!data && !error)) {
    return <QuizShell eyebrow="Quiz Lab" title="Assessment"><Loading /></QuizShell>;
  }
  if (error || !data) {
    return <QuizShell eyebrow="Quiz Lab" title="Assessment"><ErrorAlert error={error ?? "Assessment not found."} /></QuizShell>;
  }

  const { assessment, attempts } = data;
  const back = { href: `/courses/${assessment.courseId}/assessments`, label: "Course assessments" };
  const used = attempts.length;
  const remaining = assessment.maxAttempts === null ? null : assessment.maxAttempts - used;
  const outOfAttempts = remaining !== null && remaining <= 0;
  const totalPoints = assessment.questions.reduce((s, q) => s + q.points, 0);

  return (
    <QuizShell
      eyebrow={started ? "Quiz Lab · In progress" : "Quiz Lab · Cover sheet"}
      title={assessment.title}
      back={back}
      meta={!started && (
        <dl className="grid grid-cols-2 gap-2 sm:grid-cols-4">
          <Stat dark label="Questions" value={`${assessment.questions.length} · ${totalPoints} pts`} />
          <Stat dark label="Pass mark" value={`${assessment.passMarkPercent}%`} />
          <Stat dark label="Time limit" value={assessment.timeLimitMinutes ? `${assessment.timeLimitMinutes} min` : "None"} />
          <Stat
            dark
            label="Attempts"
            value={assessment.maxAttempts === null ? `${used} used (unlimited)` : `${used} of ${assessment.maxAttempts} used`}
          />
        </dl>
      )}
    >
      {submitError && <ErrorAlert error={submitError} />}
      {!isLearner ? (
        <section className={quiz.panel} aria-label="Preview">
          <p className="mb-4 rounded-xl bg-amber-50 px-4 py-2 text-sm text-amber-900">
            Preview as <strong>{roles.join(", ") || "a guest"}</strong>: correct answers are marked. Only learners can take the quiz.
          </p>
          <ol className="space-y-4">
            {[...assessment.questions].sort((a, b) => a.order - b.order).map((q, i) => (
              <li key={q.id}>
                <p className="font-serif font-bold text-teal-950">{i + 1}. {q.text} <span className="text-xs font-normal text-teal-700">({q.points} pts · {assessment.status})</span></p>
                <ul className="mt-2 grid gap-2 sm:grid-cols-2">
                  {[...q.options].sort((a, b) => a.order - b.order).map((o, oi) => (
                    <li key={o.id} className={`flex items-center gap-2 rounded-xl border-2 px-3 py-2 text-sm ${o.correct ? "border-emerald-500 bg-emerald-50 font-semibold" : "border-teal-100"}`}>
                      <LetterChip index={oi} state={o.correct ? "correct" : "idle"} />
                      {o.text}
                      {o.correct && <span className="ml-auto text-[11px] font-bold uppercase tracking-wider text-emerald-700">Correct</span>}
                    </li>
                  ))}
                </ul>
              </li>
            ))}
          </ol>
        </section>
      ) : !started ? (
        <section className={`${quiz.panel} grid gap-6 md:grid-cols-[1fr_auto] md:items-center`}>
          <div>
            {assessment.description && <p className="mb-3 text-slate-700">{assessment.description}</p>}
            <h2 className="mb-2 text-xs font-bold uppercase tracking-wider text-teal-700">Before you start</h2>
            <ul className="space-y-1.5 text-sm text-slate-700">
              <li className="flex gap-2"><span aria-hidden className="text-amber-500">◆</span>Pick one answer per question. You can change answers until you submit.</li>
              <li className="flex gap-2"><span aria-hidden className="text-amber-500">◆</span>Questions you leave blank score zero.</li>
              {assessment.timeLimitMinutes && !outOfAttempts && (
                <li className="flex gap-2">
                  <span aria-hidden className="text-amber-500">◆</span>
                  The timer starts when you press Start. Your answers are submitted automatically when time runs out.
                </li>
              )}
            </ul>
            {outOfAttempts && (
              <p role="alert" className="mt-4 rounded-xl bg-rose-50 px-4 py-2 text-sm font-semibold text-rose-800">
                You have used all your attempts for this assessment.
              </p>
            )}
          </div>
          <div className="flex flex-col gap-2 md:items-end">
            <button type="button" className={`${quiz.primary} px-8 py-3 text-base`} disabled={outOfAttempts} onClick={() => setStarted(true)}>
              {used > 0 ? "Start new attempt" : "Start"}
            </button>
            {used > 0 && (
              <Link className={quiz.ghost} href={`/assessments/${assessment.id}/attempts`}>View past attempts</Link>
            )}
          </div>
        </section>
      ) : (
        <QuizForm assessment={assessment} submitting={submitting} onSubmit={handleSubmit} />
      )}
    </QuizShell>
  );
}
