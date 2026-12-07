"use client";

import Link from "next/link";
import { ErrorAlert, formatDate, InvalidId, Loading } from "@/components/m4/Ui";
import { quiz, QuizShell, Stat } from "@/components/m4/QuizTheme";
import { useAsync } from "@/hooks/useAsync";
import { useNumericParam } from "@/hooks/useNumericParam";
import { getAssessment, getAssessmentAttempts } from "@/services/m4Api";
import type { AssessmentAttemptResponse } from "@/services/m4Types";

interface LearnerSummary {
  learnerId: number;
  name: string;
  email: string | null;
  attempts: AssessmentAttemptResponse[];
  best: number;
  passed: boolean;
}

/** Groups attempts by learner: best score, whether they have passed, newest attempt first. */
export function summariseByLearner(attempts: AssessmentAttemptResponse[]): LearnerSummary[] {
  const byLearner = new Map<number, LearnerSummary>();
  for (const a of attempts) {
    const entry = byLearner.get(a.learnerId) ?? {
      learnerId: a.learnerId,
      name: a.learnerName ?? `Learner #${a.learnerId}`,
      email: a.learnerEmail,
      attempts: [],
      best: 0,
      passed: false,
    };
    entry.attempts.push(a);
    entry.best = Math.max(entry.best, Number(a.scorePercent));
    entry.passed = entry.passed || a.passed;
    byLearner.set(a.learnerId, entry);
  }
  return [...byLearner.values()]
    .map((l) => ({ ...l, attempts: [...l.attempts].sort((x, y) => y.attemptNumber - x.attemptNumber) }))
    .sort((x, y) => x.name.localeCompare(y.name));
}

/** /assessments/[assessmentId]/results — the course trainer's (or an admin's) view of every learner's attempts. */
export function QuizResults() {
  const assessmentId = useNumericParam("assessmentId");
  const { data, error, loading } = useAsync(async () => {
    if (Number.isNaN(assessmentId)) return null;
    const [assessment, attempts] = await Promise.all([
      getAssessment(assessmentId),
      getAssessmentAttempts(assessmentId),
    ]);
    return { assessment, attempts, learners: summariseByLearner(attempts) };
  }, [assessmentId]);

  if (Number.isNaN(assessmentId)) {
    return <QuizShell eyebrow="Quiz Lab · Results" title="Quiz results"><InvalidId what="assessment" /></QuizShell>;
  }

  const learners = data?.learners ?? [];
  const passedCount = learners.filter((l) => l.passed).length;
  const average = data && data.attempts.length > 0
    ? Math.round(data.attempts.reduce((sum, a) => sum + Number(a.scorePercent), 0) / data.attempts.length)
    : null;

  return (
    <QuizShell
      eyebrow="Quiz Lab · Results"
      title={data ? `Results: ${data.assessment.title}` : "Quiz results"}
      back={data ? { href: `/courses/${data.assessment.courseId}/assessments`, label: "Course assessments" } : undefined}
      meta={data && data.attempts.length > 0 && (
        <dl className="grid grid-cols-2 gap-2 sm:max-w-xl sm:grid-cols-4">
          <Stat dark label="Learners" value={learners.length} />
          <Stat dark label="Passed" value={`${passedCount}/${learners.length}`} />
          <Stat dark label="Attempts" value={data.attempts.length} />
          <Stat dark label="Average" value={`${average}%`} />
        </dl>
      )}
    >
      {error && <ErrorAlert error={error} />}
      {loading && !data && <Loading />}
      {data && data.attempts.length === 0 && (
        <div className="rounded-2xl border-2 border-dashed border-teal-200 p-10 text-center text-sm text-teal-800">
          No learner has taken this quiz yet.
        </div>
      )}
      {learners.length > 0 && (
        <ul className="space-y-4">
          {learners.map((l) => (
            <li key={l.learnerId} className={`${quiz.panel}`}>
              <div className="flex flex-wrap items-center gap-3">
                <div className="min-w-0 flex-1">
                  <h2 className="font-serif text-lg font-bold text-teal-950">{l.name}</h2>
                  {l.email && <p className="text-xs text-slate-500">{l.email}</p>}
                </div>
                <span className="text-sm text-teal-900">
                  Best <span className="font-mono font-bold">{l.best}%</span>
                </span>
                <span className={`rounded-full px-3 py-0.5 text-[11px] font-black uppercase tracking-wider ${l.passed ? "bg-emerald-100 text-emerald-800" : "bg-rose-100 text-rose-800"}`}>
                  {l.passed ? "Passed" : "Not passed"}
                </span>
              </div>
              <ul className="mt-3 divide-y divide-teal-50">
                {l.attempts.map((a) => (
                  <li key={a.attemptId} className="flex flex-wrap items-center gap-4 py-2">
                    <span className="font-mono text-lg font-bold text-amber-500">#{a.attemptNumber}</span>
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
            </li>
          ))}
        </ul>
      )}
    </QuizShell>
  );
}
