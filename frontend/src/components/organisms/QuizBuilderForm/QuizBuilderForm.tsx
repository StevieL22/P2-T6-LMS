"use client";

import { useId, useState } from "react";
import type { FormEvent } from "react";

import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import { fromLocalInput, toLocalInput } from "@/services/assessment-routes";
import { toApiError } from "@/services/assessment-service";
import type { ApiError, Assessment, CreateAssessmentRequest, QuestionType } from "@/types/assessment";
import { LIMITS } from "@/types/assessment";

interface QuizBuilderFormProps {
    /** A DRAFT to edit; leave out to create a new quiz. */
    initial?: Assessment;
    submitLabel: string;
    onSubmit: (request: CreateAssessmentRequest) => Promise<void>;
}

interface DraftOption {
    key: number;
    text: string;
}

interface DraftQuestion {
    key: number;
    prompt: string;
    type: QuestionType;
    points: string;
    options: DraftOption[];
    /** Which option is right. One radio button group per question, so there can only ever be one. */
    correctIndex: number | null;
}

let keySeq = 0;
const nextKey = () => ++keySeq;

const blankOptions = (): DraftOption[] => [{ key: nextKey(), text: "" }, { key: nextKey(), text: "" }];
const trueFalseOptions = (): DraftOption[] => [{ key: nextKey(), text: "True" }, { key: nextKey(), text: "False" }];

function blankQuestion(): DraftQuestion {
    return { key: nextKey(), prompt: "", type: "SINGLE_CHOICE", points: "1", options: blankOptions(), correctIndex: null };
}

function fromAssessment(assessment: Assessment): DraftQuestion[] {
    return assessment.questions.map((question) => {
        const correctIndex = question.options.findIndex((o) => o.correct);
        return {
            key: nextKey(), prompt: question.prompt, type: question.type, points: String(question.points),
            options: question.options.map((o) => ({ key: nextKey(), text: o.text })),
            correctIndex: correctIndex >= 0 ? correctIndex : null,
        };
    });
}

function inRange(value: string, range: { min: number; max: number }): boolean {
    const n = Number(value);
    return value.trim() !== "" && Number.isInteger(n) && n >= range.min && n <= range.max;
}

/**
 * Organism: create or edit a quiz - details, then questions with 2 to 6 options each.
 * It checks the same rules as the backend before sending (exactly one correct option, number limits),
 * and still shows the server's error if the backend refuses.
 */
export default function QuizBuilderForm({ initial, submitLabel, onSubmit }: QuizBuilderFormProps) {
    const id = useId();
    const [title, setTitle] = useState(initial?.title ?? "");
    const [description, setDescription] = useState(initial?.description ?? "");
    const [passingScore, setPassingScore] = useState(String(initial?.passingScore ?? 70));
    const [maxAttempts, setMaxAttempts] = useState(String(initial?.maxAttempts ?? 1));
    const [timeLimit, setTimeLimit] = useState(initial?.timeLimitMinutes ? String(initial.timeLimitMinutes) : "");
    const [dueAt, setDueAt] = useState(toLocalInput(initial?.dueAt ?? null));
    const [questions, setQuestions] = useState<DraftQuestion[]>(() => (initial ? fromAssessment(initial) : [blankQuestion()]));
    const [problems, setProblems] = useState<string[]>([]);
    const [serverError, setServerError] = useState<ApiError | null>(null);
    const [saving, setSaving] = useState(false);

    function updateQuestion(key: number, change: (q: DraftQuestion) => DraftQuestion) {
        setQuestions((all) => all.map((q) => (q.key === key ? change(q) : q)));
    }

    function changeType(question: DraftQuestion, type: QuestionType) {
        updateQuestion(question.key, (q) => ({
            ...q, type, correctIndex: null, options: type === "TRUE_FALSE" ? trueFalseOptions() : blankOptions(),
        }));
    }

    function removeOption(question: DraftQuestion, index: number) {
        updateQuestion(question.key, (q) => {
            let correctIndex = q.correctIndex;
            if (correctIndex === index) correctIndex = null;
            else if (correctIndex !== null && correctIndex > index) correctIndex -= 1;
            return { ...q, correctIndex, options: q.options.filter((_, i) => i !== index) };
        });
    }

    function validate(): string[] {
        const found: string[] = [];
        if (!title.trim()) found.push("Title is required.");
        if (title.trim().length > LIMITS.titleMax) found.push("Title can be at most 255 characters.");
        if (!inRange(passingScore, LIMITS.passingScore)) found.push("Passing score must be 0 to 100.");
        if (!inRange(maxAttempts, LIMITS.maxAttempts)) found.push("Max attempts must be 1 to 10.");
        if (timeLimit.trim() && !inRange(timeLimit, LIMITS.timeLimitMinutes)) {
            found.push("Time limit must be 1 to 600 minutes.");
        }
        if (dueAt && new Date(dueAt).getTime() <= Date.now()) found.push("Due date must be in the future.");
        questions.forEach((q, i) => {
            const n = i + 1;
            if (!q.prompt.trim()) found.push(`Question ${n}: write a prompt.`);
            if (!inRange(q.points, LIMITS.points)) found.push(`Question ${n}: points must be 1 to 100.`);
            if (q.options.some((o) => !o.text.trim())) found.push(`Question ${n}: every option needs text.`);
            if (q.correctIndex === null) found.push(`Question ${n}: mark the correct option.`);
        });
        return found;
    }

    function toRequest(): CreateAssessmentRequest {
        return {
            title: title.trim(),
            description: description.trim() || null,
            passingScore: Number(passingScore),
            maxAttempts: Number(maxAttempts),
            timeLimitMinutes: timeLimit.trim() ? Number(timeLimit) : null,
            dueAt: fromLocalInput(dueAt),
            questions: questions.map((q) => ({
                prompt: q.prompt.trim(),
                type: q.type,
                points: Number(q.points),
                options: q.options.map((o, i) => ({ text: o.text.trim(), correct: i === q.correctIndex })),
            })),
        };
    }

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        const found = validate();
        setProblems(found);
        setServerError(null);
        if (found.length) return;
        setSaving(true);
        try {
            await onSubmit(toRequest());
        } catch (error) {
            setServerError(toApiError(error));
        } finally {
            setSaving(false);
        }
    }

    const input = "mt-1 w-full rounded border border-gray-300 p-2";

    return (
        <form onSubmit={handleSubmit} noValidate aria-label="Quiz builder" className="space-y-4">
            <section className="grid gap-3 rounded-lg border border-gray-200 bg-white p-4 sm:grid-cols-2">
                <div className="sm:col-span-2">
                    <label htmlFor={`${id}-title`} className="text-sm font-medium">Title</label>
                    <input id={`${id}-title`} value={title} onChange={(e) => setTitle(e.target.value)} className={input} />
                </div>
                <div className="sm:col-span-2">
                    <label htmlFor={`${id}-description`} className="text-sm font-medium">Description</label>
                    <textarea id={`${id}-description`} value={description} rows={2}
                              onChange={(e) => setDescription(e.target.value)} className={input} />
                </div>
                <div>
                    <label htmlFor={`${id}-pass`} className="text-sm font-medium">Passing score (%)</label>
                    <input id={`${id}-pass`} type="number" value={passingScore} onChange={(e) => setPassingScore(e.target.value)} className={input} />
                </div>
                <div>
                    <label htmlFor={`${id}-max`} className="text-sm font-medium">Max attempts</label>
                    <input id={`${id}-max`} type="number" value={maxAttempts} onChange={(e) => setMaxAttempts(e.target.value)} className={input} />
                </div>
                <div>
                    <label htmlFor={`${id}-limit`} className="text-sm font-medium">Time limit (minutes)</label>
                    <input id={`${id}-limit`} type="number" value={timeLimit} placeholder="No limit"
                           onChange={(e) => setTimeLimit(e.target.value)} className={input} />
                </div>
                <div>
                    <label htmlFor={`${id}-due`} className="text-sm font-medium">Due date</label>
                    <input id={`${id}-due`} type="datetime-local" value={dueAt} onChange={(e) => setDueAt(e.target.value)} className={input} />
                </div>
            </section>

            {questions.map((question, qi) => {
                const n = qi + 1;
                const base = `${id}-q${question.key}`;
                const fixed = question.type === "TRUE_FALSE";
                return (
                    <fieldset key={question.key} className="space-y-2 rounded-lg border border-gray-200 bg-white p-4">
                        <legend className="font-semibold">Question {n}</legend>
                        <label htmlFor={`${base}-prompt`} className="text-sm font-medium">Prompt</label>
                        <textarea id={`${base}-prompt`} value={question.prompt} rows={2} className={input}
                                  onChange={(e) => updateQuestion(question.key, (q) => ({ ...q, prompt: e.target.value }))} />
                        <div className="flex gap-3">
                            <div>
                                <label htmlFor={`${base}-type`} className="text-sm font-medium">Type</label>
                                <select id={`${base}-type`} value={question.type} className={input}
                                        onChange={(e) => changeType(question, e.target.value as QuestionType)}>
                                    <option value="SINGLE_CHOICE">Single choice</option>
                                    <option value="TRUE_FALSE">True / False</option>
                                </select>
                            </div>
                            <div>
                                <label htmlFor={`${base}-points`} className="text-sm font-medium">Points</label>
                                <input id={`${base}-points`} type="number" value={question.points} className={input}
                                       onChange={(e) => updateQuestion(question.key, (q) => ({ ...q, points: e.target.value }))} />
                            </div>
                        </div>
                        <p className="text-sm text-gray-600">Select the radio button next to the right answer.</p>
                        {question.options.map((option, oi) => (
                            <div key={option.key} className="flex items-center gap-2">
                                <input type="radio" name={`${base}-correct`} aria-label={`Option ${oi + 1} is correct`}
                                       checked={question.correctIndex === oi}
                                       onChange={() => updateQuestion(question.key, (q) => ({ ...q, correctIndex: oi }))} />
                                <input aria-label={`Option ${oi + 1}`} value={option.text} readOnly={fixed}
                                       className="flex-1 rounded border border-gray-300 p-1"
                                       onChange={(e) => updateQuestion(question.key, (q) => ({
                                           ...q, options: q.options.map((o, i) => (i === oi ? { ...o, text: e.target.value } : o)),
                                       }))} />
                                {!fixed && question.options.length > LIMITS.options.min && (
                                    <button type="button" aria-label={`Remove option ${oi + 1}`} onClick={() => removeOption(question, oi)}
                                            className="text-sm text-red-700">Remove</button>
                                )}
                            </div>
                        ))}
                        <div className="flex gap-3">
                            {!fixed && (
                                <button type="button" disabled={question.options.length >= LIMITS.options.max}
                                        onClick={() => updateQuestion(question.key, (q) => ({
                                            ...q, options: [...q.options, { key: nextKey(), text: "" }],
                                        }))}
                                        className="rounded border border-gray-300 px-3 py-1 text-sm disabled:opacity-50">
                                    Add option
                                </button>
                            )}
                            {questions.length > 1 && (
                                <button type="button" aria-label={`Remove question ${n}`}
                                        onClick={() => setQuestions((all) => all.filter((q) => q.key !== question.key))}
                                        className="rounded border border-red-300 px-3 py-1 text-sm text-red-700">
                                    Remove question
                                </button>
                            )}
                        </div>
                    </fieldset>
                );
            })}

            <button type="button" disabled={questions.length >= LIMITS.questionsMax}
                    onClick={() => setQuestions((all) => [...all, blankQuestion()])}
                    className="rounded border border-gray-300 px-4 py-2 disabled:opacity-50">
                Add question
            </button>

            {problems.length > 0 && (
                <ul role="alert" className="list-disc rounded border border-red-200 bg-red-50 p-3 pl-8 text-red-700">
                    {problems.map((p) => <li key={p}>{p}</li>)}
                </ul>
            )}
            {serverError && <ErrorAlert error={serverError} />}

            <div>
                <button type="submit" disabled={saving}
                        className="rounded bg-blue-700 px-4 py-2 font-semibold text-white disabled:opacity-60">
                    {submitLabel}
                </button>
            </div>
        </form>
    );
}
