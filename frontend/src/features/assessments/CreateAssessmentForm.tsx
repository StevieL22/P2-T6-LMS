"use client";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { ErrorAlert, InvalidId } from "@/components/m4/Ui";
import { LetterChip, quiz, QuizShell, Stat } from "@/components/m4/QuizTheme";
import { useNumericParam } from "@/hooks/useNumericParam";
import { createAssessment, toM4ApiError } from "@/services/m4Api";
import type { M4ApiError } from "@/services/m4Errors";
import type { CreateAssessmentRequest, QuestionType } from "@/services/m4Types";

interface DraftOption { text: string; correct: boolean }
interface DraftQuestion { key: number; text: string; type: QuestionType; points: number; options: DraftOption[] }

let keySeq = 0;
const TRUE_FALSE: DraftOption[] = [{ text: "True", correct: true }, { text: "False", correct: false }];
const newQuestion = (): DraftQuestion => ({
  key: ++keySeq,
  text: "",
  type: "SINGLE_CHOICE",
  points: 1,
  options: [{ text: "", correct: true }, { text: "", correct: false }],
});

/** Client-side checks that mirror the backend's validation (CreateAssessmentRequest / QuestionRequest). */
export function validateAssessment(req: CreateAssessmentRequest): string[] {
  const problems: string[] = [];
  if (!req.title.trim()) problems.push("Add a title.");
  if (req.passMarkPercent < 0 || req.passMarkPercent > 100) problems.push("Pass mark must be between 0 and 100.");
  if (req.timeLimitMinutes !== null && req.timeLimitMinutes <= 0) problems.push("Time limit must be more than 0, or blank.");
  if (req.maxAttempts !== null && req.maxAttempts <= 0) problems.push("Max attempts must be more than 0, or blank.");
  if (req.questions.length === 0) problems.push("Add at least one question.");
  req.questions.forEach((q, i) => {
    const n = i + 1;
    if (!q.text.trim()) problems.push(`Question ${n} needs text.`);
    if (q.points <= 0) problems.push(`Question ${n} needs at least 1 point.`);
    if (q.options.length < 2 || q.options.length > 6) problems.push(`Question ${n} needs 2 to 6 options.`);
    if (q.options.some((o) => !o.text.trim())) problems.push(`Question ${n} has an empty option.`);
    if (q.options.filter((o) => o.correct).length !== 1) problems.push(`Question ${n} needs exactly one correct option.`);
  });
  return problems;
}

const toNullableInt = (v: string) => (v.trim() === "" ? null : Number(v));

/** /courses/[courseId]/assessments/new — trainer builds a quiz (saved as DRAFT). */
export function CreateAssessmentForm() {
  const courseId = useNumericParam("courseId");
  const router = useRouter();
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [passMark, setPassMark] = useState("70");
  const [timeLimit, setTimeLimit] = useState("");
  const [maxAttempts, setMaxAttempts] = useState("");
  const [questions, setQuestions] = useState<DraftQuestion[]>(() => [{ ...newQuestion(), key: 0 }]); // fixed key so server and client HTML match
  const [problems, setProblems] = useState<string[]>([]);
  const [apiError, setApiError] = useState<M4ApiError | null>(null);
  const [saving, setSaving] = useState(false);

  if (Number.isNaN(courseId)) {
    return <QuizShell eyebrow="Quiz Lab · Builder" title="New assessment"><InvalidId what="course" /></QuizShell>;
  }

  const updateQuestion = (key: number, change: Partial<DraftQuestion>) =>
    setQuestions((qs) => qs.map((q) => (q.key === key ? { ...q, ...change } : q)));

  const setType = (q: DraftQuestion, type: QuestionType) =>
    updateQuestion(q.key, {
      type,
      options: type === "TRUE_FALSE" ? TRUE_FALSE.map((o) => ({ ...o })) : [{ text: "", correct: true }, { text: "", correct: false }],
    });

  const updateOption = (q: DraftQuestion, index: number, change: Partial<DraftOption>) =>
    updateQuestion(q.key, {
      options: q.options.map((o, i) => {
        if (change.correct) return { ...o, correct: i === index };
        return i === index ? { ...o, ...change } : o;
      }),
    });

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const req: CreateAssessmentRequest = {
      title: title.trim(),
      description: description.trim(),
      passMarkPercent: Number(passMark),
      timeLimitMinutes: toNullableInt(timeLimit),
      maxAttempts: toNullableInt(maxAttempts),
      questions: questions.map((q) => ({
        text: q.text.trim(),
        type: q.type,
        points: q.points,
        options: q.options.map((o) => ({ text: o.text.trim(), correct: o.correct })),
      })),
    };
    const found = validateAssessment(req);
    setProblems(found);
    setApiError(null);
    if (found.length > 0) return;
    setSaving(true);
    try {
      await createAssessment(courseId, req);
      router.push(`/courses/${courseId}/assessments`);
    } catch (err) {
      setApiError(toM4ApiError(err));
      setSaving(false);
    }
  }

  const totalPoints = questions.reduce((sum, q) => sum + (Number.isFinite(q.points) ? q.points : 0), 0);
  const pointsToPass = Math.ceil((totalPoints * (Number(passMark) || 0)) / 100);

  return (
    <QuizShell eyebrow="Quiz Lab · Builder" title="New assessment" back={{ href: `/courses/${courseId}/assessments`, label: "Course assessments" }}>
      <form onSubmit={handleSubmit} noValidate className="grid gap-6 lg:grid-cols-[18rem_1fr]">
        <aside className="space-y-4 lg:sticky lg:top-4 lg:self-start">
          <section className={quiz.panel} aria-label="Quiz settings">
            <h2 className="mb-3 font-serif text-lg font-bold text-teal-950">Settings</h2>
            <div className="space-y-3">
              <label className={quiz.label}>
                Title
                <input className={quiz.input} value={title} onChange={(e) => setTitle(e.target.value)} maxLength={200} />
              </label>
              <label className={quiz.label}>
                Description
                <textarea className={quiz.input} rows={3} value={description} onChange={(e) => setDescription(e.target.value)} maxLength={2000} />
              </label>
              <label className={quiz.label}>
                Pass mark (%)
                <input className={quiz.input} type="number" min={0} max={100} value={passMark} onChange={(e) => setPassMark(e.target.value)} />
              </label>
              <div className="grid grid-cols-2 gap-3">
                <label className={quiz.label}>
                  Time limit (minutes)
                  <input className={quiz.input} type="number" min={1} placeholder="None" value={timeLimit} onChange={(e) => setTimeLimit(e.target.value)} />
                </label>
                <label className={quiz.label}>
                  Max attempts
                  <input className={quiz.input} type="number" min={1} placeholder="∞" value={maxAttempts} onChange={(e) => setMaxAttempts(e.target.value)} />
                </label>
              </div>
            </div>
          </section>
          <section className="rounded-2xl bg-teal-950 p-5 text-teal-50" aria-label="Quiz summary">
            <dl className="grid grid-cols-2 gap-2">
              <Stat dark label="Questions" value={questions.length} />
              <Stat dark label="Points" value={totalPoints} />
            </dl>
            <p className="mt-3 text-xs text-teal-200">
              Learners need <strong className="text-amber-300">{pointsToPass}</strong> of {totalPoints} points to pass.
            </p>
            <button type="submit" className={`${quiz.primary} mt-4 w-full`} disabled={saving}>
              {saving ? "Saving…" : "Save as draft"}
            </button>
          </section>
        </aside>

        <div className="space-y-4">
          {problems.length > 0 && (
            <div role="alert" className="rounded-2xl border-l-4 border-rose-500 bg-rose-50 px-5 py-3 text-sm text-rose-900">
              <p className="mb-1 font-bold">Fix these before saving:</p>
              <ul className="list-disc pl-5">{problems.map((p) => <li key={p}>{p}</li>)}</ul>
            </div>
          )}
          {apiError && <ErrorAlert error={apiError} />}

          {questions.map((q, qi) => (
            <fieldset key={q.key} className={`${quiz.panel} space-y-4`}>
              <div className="flex items-center gap-3">
                <span aria-hidden className="flex h-9 w-9 items-center justify-center rounded-full bg-teal-950 font-mono text-sm font-bold text-amber-300">
                  {qi + 1}
                </span>
                <legend className="font-serif text-lg font-bold text-teal-950">Question {qi + 1}</legend>
                <div className="ml-auto flex items-center gap-2">
                  <div role="group" aria-label={`Question ${qi + 1} type`} className="flex rounded-full bg-teal-50 p-1 text-xs font-bold">
                    {(["SINGLE_CHOICE", "TRUE_FALSE"] as QuestionType[]).map((t) => (
                      <button
                        key={t}
                        type="button"
                        aria-pressed={q.type === t}
                        onClick={() => q.type !== t && setType(q, t)}
                        className={`rounded-full px-3 py-1 ${q.type === t ? "bg-teal-800 text-white" : "text-teal-800 hover:bg-teal-100"}`}
                      >
                        {t === "SINGLE_CHOICE" ? "Single choice" : "True / false"}
                      </button>
                    ))}
                  </div>
                  {questions.length > 1 && (
                    <button type="button" className={quiz.danger} onClick={() => setQuestions((qs) => qs.filter((x) => x.key !== q.key))}>
                      Remove
                    </button>
                  )}
                </div>
              </div>
              <div className="grid gap-3 sm:grid-cols-[1fr_6rem]">
                <label className={quiz.label}>
                  Question text
                  <textarea className={quiz.input} rows={2} value={q.text} onChange={(e) => updateQuestion(q.key, { text: e.target.value })} />
                </label>
                <label className={quiz.label}>
                  Points
                  <input className={quiz.input} type="number" min={1} value={q.points} onChange={(e) => updateQuestion(q.key, { points: Number(e.target.value) })} />
                </label>
              </div>
              <div>
                <p className={`${quiz.label} mb-2`}>Answers · tap the letter of the correct one</p>
                <ul className="space-y-2">
                  {q.options.map((o, oi) => (
                    <li
                      key={oi}
                      className={`flex items-center gap-3 rounded-xl border-2 px-3 py-2 ${o.correct ? "border-emerald-500 bg-emerald-50" : "border-teal-100"}`}
                    >
                      <label className="relative cursor-pointer">
                        <input
                          type="radio"
                          className="peer sr-only"
                          name={`correct-${q.key}`}
                          aria-label={`Option ${oi + 1} is correct`}
                          checked={o.correct}
                          onChange={() => updateOption(q, oi, { correct: true })}
                        />
                        <LetterChip index={oi} state={o.correct ? "correct" : "idle"} />
                        <span aria-hidden className="pointer-events-none absolute inset-0 rounded-lg peer-focus-visible:ring-2 peer-focus-visible:ring-amber-400" />
                      </label>
                      <input
                        className="w-full border-0 border-b border-dashed border-teal-200 bg-transparent px-1 py-1 text-sm text-slate-900 focus:border-amber-500 focus:outline-none"
                        aria-label={`Question ${qi + 1} option ${oi + 1}`}
                        placeholder={`Answer ${String.fromCharCode(65 + oi)}`}
                        value={o.text}
                        readOnly={q.type === "TRUE_FALSE"}
                        onChange={(e) => updateOption(q, oi, { text: e.target.value })}
                      />
                      {o.correct && <span className="shrink-0 text-[11px] font-bold uppercase tracking-wider text-emerald-700">Correct</span>}
                      {q.type === "SINGLE_CHOICE" && q.options.length > 2 && (
                        <button
                          type="button"
                          className={quiz.danger}
                          aria-label={`Remove option ${oi + 1}`}
                          onClick={() => {
                            const remaining = q.options.filter((_, i) => i !== oi);
                            if (!remaining.some((x) => x.correct)) remaining[0] = { ...remaining[0], correct: true };
                            updateQuestion(q.key, { options: remaining });
                          }}
                        >
                          ✕
                        </button>
                      )}
                    </li>
                  ))}
                </ul>
                {q.type === "SINGLE_CHOICE" && q.options.length < 6 && (
                  <button
                    type="button"
                    className="mt-2 text-sm font-semibold text-teal-800 hover:text-amber-600"
                    onClick={() => updateQuestion(q.key, { options: [...q.options, { text: "", correct: false }] })}
                  >
                    + Add answer
                  </button>
                )}
              </div>
            </fieldset>
          ))}

          <button
            type="button"
            className="w-full rounded-2xl border-2 border-dashed border-teal-300 py-4 text-sm font-bold text-teal-800 hover:border-amber-400 hover:bg-amber-50"
            onClick={() => setQuestions((qs) => [...qs, newQuestion()])}
          >
            + Add question
          </button>
        </div>
      </form>
    </QuizShell>
  );
}
