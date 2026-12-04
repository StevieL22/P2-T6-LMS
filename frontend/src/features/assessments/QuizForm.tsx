"use client";

import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { LetterChip, quiz } from "@/components/m4/QuizTheme";
import type { AssessmentResponse, SubmitAttemptRequest } from "@/services/m4Types";

/** Formats seconds as m:ss. */
export function formatClock(totalSeconds: number): string {
  const s = Math.max(0, totalSeconds);
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`;
}

/**
 * The questions themselves. Pure UI: it collects answers and hands a SubmitAttemptRequest
 * to onSubmit. Auto-submits when the time limit runs out.
 */
export function QuizForm({ assessment, submitting, onSubmit }: {
  assessment: AssessmentResponse;
  submitting: boolean;
  onSubmit: (body: SubmitAttemptRequest) => void;
}) {
  const questions = [...assessment.questions].sort((a, b) => a.order - b.order);
  const [answers, setAnswers] = useState<Record<number, number>>({});
  const [confirmUnanswered, setConfirmUnanswered] = useState(false);
  const [secondsLeft, setSecondsLeft] = useState<number | null>(
    assessment.timeLimitMinutes ? assessment.timeLimitMinutes * 60 : null,
  );
  const submitted = useRef(false);

  const answeredCount = questions.filter((q) => answers[q.id] !== undefined).length;

  const send = useCallback(() => {
    if (submitted.current) return;
    submitted.current = true;
    onSubmit({
      answers: Object.entries(answers).map(([questionId, selectedOptionId]) => ({
        questionId: Number(questionId),
        selectedOptionId,
      })),
    });
  }, [answers, onSubmit]);

  // Countdown.
  const timed = secondsLeft !== null;
  useEffect(() => {
    if (!timed) return;
    const id = setInterval(() => setSecondsLeft((s) => (s === null ? s : s - 1)), 1000);
    return () => clearInterval(id);
  }, [timed]);

  // Time's up: submit whatever has been answered.
  useEffect(() => {
    if (secondsLeft !== null && secondsLeft <= 0) send();
  }, [secondsLeft, send]);

  // Let a failed submit be retried.
  useEffect(() => {
    if (!submitting) submitted.current = false;
  }, [submitting]);

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (answeredCount === 0) return;
    if (answeredCount < questions.length && !confirmUnanswered) {
      setConfirmUnanswered(true);
      return;
    }
    send();
  }

  const progress = questions.length === 0 ? 0 : Math.round((answeredCount / questions.length) * 100);

  return (
    <form onSubmit={handleSubmit} className="grid gap-6 md:grid-cols-[13rem_1fr]">
      {/* Navigator rail: progress, timer and a jump-to button per question. */}
      <aside className="md:sticky md:top-4 md:self-start">
        <div className="rounded-2xl bg-teal-950 p-4 text-teal-50">
          {secondsLeft !== null && (
            <div className="mb-4 text-center">
              <p className="text-[11px] font-bold uppercase tracking-wider text-teal-300">Time left</p>
              <span
                role="timer"
                aria-label="Time left"
                className={`font-mono text-3xl font-bold ${secondsLeft <= 60 ? "text-rose-400" : "text-amber-300"}`}
              >
                {formatClock(secondsLeft)}
              </span>
            </div>
          )}
          <p className="text-sm font-semibold">{answeredCount} of {questions.length} answered</p>
          <div className="mt-2 h-2 overflow-hidden rounded-full bg-teal-800" aria-hidden>
            <div className="h-full rounded-full bg-amber-400 transition-all" style={{ width: `${progress}%` }} />
          </div>
          <ol className="mt-4 grid grid-cols-5 gap-1.5" aria-label="Jump to question">
            {questions.map((q, i) => {
              const done = answers[q.id] !== undefined;
              return (
                <li key={q.id}>
                  <a
                    href={`#q-${q.id}`}
                    aria-label={`Question ${i + 1}${done ? ", answered" : ", not answered"}`}
                    className={`flex h-8 items-center justify-center rounded-md font-mono text-xs font-bold ${done ? "bg-amber-400 text-teal-950" : "bg-teal-800 text-teal-200 hover:bg-teal-700"}`}
                  >
                    {i + 1}
                  </a>
                </li>
              );
            })}
          </ol>
        </div>
      </aside>

      <div className="space-y-4">
        {questions.map((q, i) => (
          <fieldset key={q.id} id={`q-${q.id}`} className={`${quiz.panel} scroll-mt-4`}>
            <legend className="sr-only">{i + 1}. {q.text}</legend>
            <div className="mb-4 flex items-start gap-3" aria-hidden>
              <span className="font-mono text-3xl font-bold leading-none text-amber-400">{String(i + 1).padStart(2, "0")}</span>
              <div className="flex-1">
                <p className="font-serif text-lg font-bold text-teal-950">{q.text}</p>
                <p className="text-xs font-semibold uppercase tracking-wider text-teal-700">
                  {q.points} {q.points === 1 ? "point" : "points"} · {q.type === "TRUE_FALSE" ? "True or false" : "Choose one"}
                </p>
              </div>
            </div>
            <div className={`grid gap-2 ${q.options.length === 2 ? "sm:grid-cols-2" : ""}`}>
              {[...q.options].sort((a, b) => a.order - b.order).map((o, oi) => {
                const selected = answers[q.id] === o.id;
                return (
                  <label
                    key={o.id}
                    className={`flex cursor-pointer items-center gap-3 rounded-xl border-2 px-3 py-2.5 text-sm transition-colors has-[:focus-visible]:ring-2 has-[:focus-visible]:ring-amber-300 ${selected ? "border-amber-400 bg-amber-50 font-semibold text-teal-950" : "border-teal-100 text-slate-800 hover:border-teal-300"}`}
                  >
                    <input
                      type="radio"
                      className="sr-only"
                      name={`q-${q.id}`}
                      value={o.id}
                      aria-label={o.text}
                      checked={selected}
                      onChange={() => {
                        setAnswers((a) => ({ ...a, [q.id]: o.id }));
                        setConfirmUnanswered(false);
                      }}
                    />
                    <LetterChip index={oi} state={selected ? "selected" : "idle"} />
                    <span>{o.text}</span>
                  </label>
                );
              })}
            </div>
          </fieldset>
        ))}

        {confirmUnanswered && (
          <p role="alert" className="rounded-2xl border-l-4 border-amber-500 bg-amber-50 px-5 py-3 text-sm text-amber-900">
            You have {questions.length - answeredCount} unanswered question(s). They will score zero. Press submit again to confirm.
          </p>
        )}
        <div className="flex justify-end">
          <button type="submit" className={`${quiz.primary} px-8 py-3 text-base`} disabled={submitting || answeredCount === 0}>
            {submitting ? "Submitting…" : confirmUnanswered ? "Submit anyway" : "Submit answers"}
          </button>
        </div>
      </div>
    </form>
  );
}
