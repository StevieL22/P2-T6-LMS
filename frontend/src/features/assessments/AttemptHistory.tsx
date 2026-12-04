"use client";

import Link from "next/link";
import { ErrorAlert, formatDate, InvalidId, Loading } from "@/components/m4/Ui";
import { quiz, QuizShell, Stat } from "@/components/m4/QuizTheme";
import { useAsync } from "@/hooks/useAsync";
import { useNumericParam } from "@/hooks/useNumericParam";
import { getAssessment, getMyAttempts } from "@/services/m4Api";

/** /assessments/[assessmentId]/attempts — the learner's attempt history for one quiz. */
export function AttemptHistory() {
  const assessmentId = useNumericParam("assessmentId");
  const { data, error, loading } = useAsync(async () => {
    if (Number.isNaN(assessmentId)) return null;
    const [assessment, attempts] = await Promise.all([getAssessment(assessmentId), getMyAttempts(assessmentId)]);
    return { assessment, attempts: [...attempts].sort((a, b) => b.attemptNumber - a.attemptNumber) };
  }, [assessmentId]);

  if (Number.isNaN(assessmentId)) {
    return <QuizShell eyebrow="Quiz Lab · History" title="My attempts"><InvalidId what="assessment" /></QuizShell>;
  }

  const best = data?.attempts.reduce<number | null>((m, a) => (m === null || a.scorePercent > m ? a.scorePercent : m), null);
  const chronological = data ? [...data.attempts].reverse() : [];
  const passMark = data?.assessment.passMarkPercent ?? 0;

  return (
    <QuizShell
      eyebrow="Quiz Lab · History"
      title={data ? `My attempts: ${data.assessment.title}` : "My attempts"}
      back={data ? { href: `/courses/${data.assessment.courseId}/assessments`, label: "Course assessments" } : undefined}
      actions={data && <Link className={quiz.primary} href={`/assessments/${assessmentId}`}>Take quiz</Link>}
      meta={data && data.attempts.length > 0 && (
        <dl className="grid grid-cols-3 gap-2 sm:max-w-md">
          <Stat dark label="Best score" value={`${best}%`} />
          <Stat dark label="Pass mark" value={`${passMark}%`} />
          <Stat dark label="Attempts" value={data.attempts.length} />
        </dl>
      )}
    >
      {error && <ErrorAlert error={error} />}
      {loading && !data && <Loading />}
      {data && data.attempts.length === 0 && (
        <div className="rounded-2xl border-2 border-dashed border-teal-200 p-10 text-center text-sm text-teal-800">
          You haven&apos;t attempted this quiz yet.
        </div>
      )}
      {data && data.attempts.length > 0 && (
        <>
          <section className={`${quiz.panel} mb-5`} aria-label="Score trend">
            <h2 className="mb-3 text-xs font-bold uppercase tracking-[0.2em] text-teal-700">Score trend</h2>
            <div className="relative flex h-40 items-end gap-3 border-b-2 border-teal-100 px-2">
              <div
                aria-hidden
                className="absolute inset-x-0 border-t-2 border-dashed border-amber-400"
                style={{ bottom: `${passMark}%` }}
              >
                <span className="absolute -top-5 right-0 text-[10px] font-bold uppercase tracking-wider text-amber-600">Pass {passMark}%</span>
              </div>
              {chronological.map((a) => (
                <div key={a.attemptId} className="flex h-full flex-1 flex-col items-center justify-end" title={`Attempt ${a.attemptNumber}: ${a.scorePercent}%`}>
                  <span className="mb-1 font-mono text-[11px] font-bold text-teal-900">{a.scorePercent}%</span>
                  <div
                    className={`w-full max-w-12 rounded-t-lg ${a.passed ? "bg-emerald-500" : "bg-rose-400"}`}
                    style={{ height: `${Math.max(2, Number(a.scorePercent))}%` }}
                  />
                </div>
              ))}
            </div>
            <div className="mt-1 flex gap-3 px-2" aria-hidden>
              {chronological.map((a) => (
                <span key={a.attemptId} className="flex-1 text-center font-mono text-[11px] text-slate-500">#{a.attemptNumber}</span>
              ))}
            </div>
          </section>

          <ul className="space-y-2">
            {data.attempts.map((a) => (
              <li key={a.attemptId} className="flex flex-wrap items-center gap-4 rounded-xl bg-white px-4 py-3 shadow-sm ring-1 ring-teal-100">
                <span className="font-mono text-2xl font-bold text-amber-500">#{a.attemptNumber}</span>
                <div className="min-w-0 flex-1">
                  <p className="font-semibold text-teal-950">{a.score}/{a.maxScore} ({a.scorePercent}%)</p>
                  <p className="text-xs text-slate-500">{formatDate(a.submittedAt)}</p>
                </div>
                <span className={`rounded-full px-3 py-0.5 text-[11px] font-black uppercase tracking-wider ${a.passed ? "bg-emerald-100 text-emerald-800" : "bg-rose-100 text-rose-800"}`}>
                  {a.passed ? "Passed" : "Failed"}
                </span>
                <Link className={quiz.ghost} href={`/attempts/${a.attemptId}`}>View</Link>
              </li>
            ))}
          </ul>
        </>
      )}
    </QuizShell>
  );
}
