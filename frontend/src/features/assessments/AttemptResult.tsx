"use client";

import Link from "next/link";
import { ErrorAlert, formatDate, InvalidId, Loading } from "@/components/m4/Ui";
import { LetterChip, quiz, QuizShell, ScoreRing } from "@/components/m4/QuizTheme";
import { useAsync } from "@/hooks/useAsync";
import { useNumericParam } from "@/hooks/useNumericParam";
import { getAssessment, getAttempt } from "@/services/m4Api";

/** /attempts/[attemptId] — score, pass/fail and a per-question breakdown. */
export function AttemptResult() {
  const attemptId = useNumericParam("attemptId");
  const { data, error, loading } = useAsync(async () => {
    if (Number.isNaN(attemptId)) return null;
    const attempt = await getAttempt(attemptId);
    const assessment = await getAssessment(attempt.assessmentId);
    return { attempt, assessment };
  }, [attemptId]);

  if (Number.isNaN(attemptId)) return <QuizShell eyebrow="Quiz Lab · Result" title="Result"><InvalidId what="attempt" /></QuizShell>;
  if (error) return <QuizShell eyebrow="Quiz Lab · Result" title="Result"><ErrorAlert error={error} /></QuizShell>;
  if (loading || !data) return <QuizShell eyebrow="Quiz Lab · Result" title="Result"><Loading /></QuizShell>;

  const { attempt, assessment } = data;
  const questions = [...assessment.questions].sort((a, b) => a.order - b.order);
  const correctCount = attempt.questionResults.filter((r) => r.correct).length;

  return (
    <QuizShell
      eyebrow={`Quiz Lab · Result · Attempt ${attempt.attemptNumber}`}
      title={`${assessment.title}: attempt ${attempt.attemptNumber}`}
      back={{ href: `/assessments/${assessment.id}/attempts`, label: "My attempts" }}
    >
      <section className={`${quiz.panel} mb-6 flex flex-col items-center gap-6 sm:flex-row`}>
        <ScoreRing percent={Number(attempt.scorePercent)} passMark={assessment.passMarkPercent} passed={attempt.passed} />
        <div className="flex-1 text-center sm:text-left">
          <p
            className={`inline-block rounded-full px-4 py-1 text-sm font-black uppercase tracking-widest ${attempt.passed ? "bg-emerald-600 text-white" : "bg-rose-600 text-white"}`}
          >
            {attempt.passed ? "Passed" : "Not passed"}
          </p>
          <p className="mt-2 font-serif text-4xl font-bold text-teal-950">{attempt.scorePercent}%</p>
          <p className="mt-1 text-sm text-slate-600">
            {attempt.score} of {attempt.maxScore} points · {correctCount} of {questions.length} right · Pass mark {assessment.passMarkPercent}%
          </p>
          <p className="text-xs text-slate-500">Submitted {formatDate(attempt.submittedAt)}</p>
          <div className="mt-4 flex flex-wrap justify-center gap-2 sm:justify-start">
            <Link className={quiz.primary} href={`/assessments/${assessment.id}`}>Back to quiz</Link>
            <Link className={quiz.ghost} href={`/courses/${assessment.courseId}/assessments`}>Course assessments</Link>
          </div>
        </div>
      </section>

      <h2 className="mb-3 text-xs font-bold uppercase tracking-[0.2em] text-teal-700">Your answers</h2>
      <ol className="space-y-2">
        {questions.map((q, i) => {
          const r = attempt.questionResults.find((x) => x.questionId === q.id);
          const options = [...q.options].sort((a, b) => a.order - b.order);
          const chosenIndex = options.findIndex((o) => o.id === r?.selectedOptionId);
          const chosen = chosenIndex >= 0 ? options[chosenIndex] : undefined;
          const status = !r || r.selectedOptionId === null ? "unanswered" : r.correct ? "correct" : "incorrect";
          const tone = {
            correct: { border: "border-l-emerald-500", mark: "✓", markClass: "bg-emerald-600", label: "Correct" },
            incorrect: { border: "border-l-rose-500", mark: "✗", markClass: "bg-rose-600", label: "Incorrect" },
            unanswered: { border: "border-l-slate-300", mark: "–", markClass: "bg-slate-400", label: "Not answered" },
          }[status];
          return (
            <li key={q.id} className={`flex items-center gap-4 rounded-xl border-l-8 bg-white px-4 py-3 shadow-sm ring-1 ring-teal-50 ${tone.border}`}>
              <span aria-hidden className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-sm font-bold text-white ${tone.markClass}`}>
                {tone.mark}
              </span>
              <div className="min-w-0 flex-1">
                <p className="font-medium text-teal-950">{i + 1}. {q.text}</p>
                <p className="mt-1 flex items-center gap-2 text-sm text-slate-600">
                  {chosen && <LetterChip index={chosenIndex} state={status === "correct" ? "correct" : "wrong"} />}
                  <span>Your answer: <strong>{chosen ? chosen.text : "—"}</strong></span>
                </p>
              </div>
              <div className="shrink-0 text-right">
                <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">{tone.label}</p>
                <p className="font-mono text-sm font-bold text-teal-950">{r?.pointsAwarded ?? 0}/{q.points} points</p>
              </div>
            </li>
          );
        })}
      </ol>
    </QuizShell>
  );
}
