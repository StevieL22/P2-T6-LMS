"use client";

import { useId, useState } from "react";
import type { FormEvent } from "react";

import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import { fromLocalInput, toLocalInput } from "@/services/assessment-routes";
import { toApiError } from "@/services/assessment-service";
import { ui } from "@/styles/assessment-ui";
import type { ApiError, Assessment, CreateAssessmentRequest, QuestionRequest, QuestionType } from "@/types/assessment";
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

interface DraftTestCase {
    key: number;
    input: string;
    expectedOutput: string;
    /** true = learners see it; false = hidden, only run when they submit. */
    sample: boolean;
}

interface DraftQuestion {
    key: number;
    prompt: string;
    type: QuestionType;
    points: string;
    options: DraftOption[];
    /** Which option is right. One radio button group per question, so there can only ever be one. */
    correctIndex: number | null;
    /** CODING questions only (Java). */
    starterCode: string;
    testCases: DraftTestCase[];
}

let keySeq = 0;
const nextKey = () => ++keySeq;

const blankOptions = (): DraftOption[] => [{ key: nextKey(), text: "" }, { key: nextKey(), text: "" }];
const trueFalseOptions = (): DraftOption[] => [{ key: nextKey(), text: "True" }, { key: nextKey(), text: "False" }];

/** The first test case is a sample (learners need at least one to see the input/output format). */
const blankTestCase = (sample: boolean): DraftTestCase => ({ key: nextKey(), input: "", expectedOutput: "", sample });

function blankQuestion(): DraftQuestion {
    return { key: nextKey(), prompt: "", type: "SINGLE_CHOICE", points: "1", options: blankOptions(), correctIndex: null,
        starterCode: "", testCases: [] };
}

function fromAssessment(assessment: Assessment): DraftQuestion[] {
    return assessment.questions.map((question) => {
        const correctIndex = question.options.findIndex((o) => o.correct);
        return {
            key: nextKey(), prompt: question.prompt, type: question.type, points: String(question.points),
            options: question.options.map((o) => ({ key: nextKey(), text: o.text })),
            correctIndex: correctIndex >= 0 ? correctIndex : null,
            starterCode: question.starterCode ?? "",
            testCases: (question.testCases ?? []).map((t) => ({
                key: nextKey(), input: t.input, expectedOutput: t.expectedOutput, sample: t.sample ?? false })),
        };
    });
}

/** Choice questions keep exactly the old request shape; CODING questions add language, starter code, tests. */
function toQuestionRequest(q: DraftQuestion): QuestionRequest {
    const base = { prompt: q.prompt.trim(), type: q.type, points: Number(q.points) };
    if (q.type !== "CODING") {
        return { ...base, options: q.options.map((o, i) => ({ text: o.text.trim(), correct: i === q.correctIndex })) };
    }
    return {
        ...base, options: [], language: "JAVA", starterCode: q.starterCode.trim() ? q.starterCode : null,
        // input/output are sent exactly as typed: spaces can matter to a program
        testCases: q.testCases.map((t) => ({ input: t.input, expectedOutput: t.expectedOutput, sample: t.sample })),
    };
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
            ...q, type, correctIndex: null,
            options: type === "CODING" ? [] : type === "TRUE_FALSE" ? trueFalseOptions() : blankOptions(),
            testCases: type === "CODING" ? [blankTestCase(true)] : [],
        }));
    }

    function updateTestCase(question: DraftQuestion, index: number, change: Partial<DraftTestCase>) {
        updateQuestion(question.key, (q) => ({
            ...q, testCases: q.testCases.map((t, i) => (i === index ? { ...t, ...change } : t)),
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
            if (q.type === "CODING") {
                if (q.testCases.length === 0) found.push(`Question ${n}: add at least one test case.`);
                if (q.testCases.some((t) => !t.expectedOutput.trim())) {
                    found.push(`Question ${n}: every test case needs an expected output.`);
                }
                if (q.testCases.length > 0 && !q.testCases.some((t) => t.sample)) {
                    found.push(`Question ${n}: mark at least one test case as a sample.`);
                }
                return;
            }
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
            questions: questions.map(toQuestionRequest),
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

    const input = `mt-1 ${ui.input}`;

    return (
        <form onSubmit={handleSubmit} noValidate aria-label="Quiz builder" className="space-y-4">
            <section className={`grid gap-4 sm:grid-cols-2 ${ui.card}`}>
                <div className="sm:col-span-2">
                    <label htmlFor={`${id}-title`} className={ui.label}>Title</label>
                    <input id={`${id}-title`} value={title} onChange={(e) => setTitle(e.target.value)} className={input} />
                </div>
                <div className="sm:col-span-2">
                    <label htmlFor={`${id}-description`} className={ui.label}>Description</label>
                    <textarea id={`${id}-description`} value={description} rows={2}
                              onChange={(e) => setDescription(e.target.value)} className={input} />
                </div>
                <div>
                    <label htmlFor={`${id}-pass`} className={ui.label}>Passing score (%)</label>
                    <input id={`${id}-pass`} type="number" value={passingScore} onChange={(e) => setPassingScore(e.target.value)} className={input} />
                </div>
                <div>
                    <label htmlFor={`${id}-max`} className={ui.label}>Max attempts</label>
                    <input id={`${id}-max`} type="number" value={maxAttempts} onChange={(e) => setMaxAttempts(e.target.value)} className={input} />
                </div>
                <div>
                    <label htmlFor={`${id}-limit`} className={ui.label}>Time limit (minutes)</label>
                    <input id={`${id}-limit`} type="number" value={timeLimit} placeholder="No limit"
                           onChange={(e) => setTimeLimit(e.target.value)} className={input} />
                </div>
                <div>
                    <label htmlFor={`${id}-due`} className={ui.label}>Due date</label>
                    <input id={`${id}-due`} type="datetime-local" value={dueAt} onChange={(e) => setDueAt(e.target.value)} className={input} />
                </div>
            </section>

            {questions.map((question, qi) => {
                const n = qi + 1;
                const base = `${id}-q${question.key}`;
                const fixed = question.type === "TRUE_FALSE";
                const coding = question.type === "CODING";
                return (
                    <fieldset key={question.key} className={`space-y-3 ${ui.card}`}>
                        <legend className="rounded-md bg-white px-1 font-semibold text-[#172554]">Question {n}</legend>
                        <label htmlFor={`${base}-prompt`} className={ui.label}>Prompt</label>
                        <textarea id={`${base}-prompt`} value={question.prompt} rows={2} className={input}
                                  onChange={(e) => updateQuestion(question.key, (q) => ({ ...q, prompt: e.target.value }))} />
                        <div className="flex gap-3">
                            <div>
                                <label htmlFor={`${base}-type`} className={ui.label}>Type</label>
                                <select id={`${base}-type`} value={question.type} className={input}
                                        onChange={(e) => changeType(question, e.target.value as QuestionType)}>
                                    <option value="SINGLE_CHOICE">Single choice</option>
                                    <option value="TRUE_FALSE">True / False</option>
                                    <option value="CODING">Coding (Java)</option>
                                </select>
                            </div>
                            <div>
                                <label htmlFor={`${base}-points`} className={ui.label}>Points</label>
                                <input id={`${base}-points`} type="number" value={question.points} className={input}
                                       onChange={(e) => updateQuestion(question.key, (q) => ({ ...q, points: e.target.value }))} />
                            </div>
                        </div>
                        {coding && (
                            <CodingFields base={base} question={question}
                                          onStarterCode={(starterCode) => updateQuestion(question.key, (q) => ({ ...q, starterCode }))}
                                          onTestCase={(index, change) => updateTestCase(question, index, change)}
                                          onAddTestCase={() => updateQuestion(question.key, (q) => ({
                                              ...q, testCases: [...q.testCases, blankTestCase(false)] }))}
                                          onRemoveTestCase={(index) => updateQuestion(question.key, (q) => ({
                                              ...q, testCases: q.testCases.filter((_, i) => i !== index) }))} />
                        )}
                        {!coding && <p className={ui.muted}>Select the radio button next to the right answer.</p>}
                        {question.options.map((option, oi) => (
                            <div key={option.key} className="flex items-center gap-2">
                                <input type="radio" name={`${base}-correct`} aria-label={`Option ${oi + 1} is correct`}
                                       checked={question.correctIndex === oi}
                                       onChange={() => updateQuestion(question.key, (q) => ({ ...q, correctIndex: oi }))} />
                                <input aria-label={`Option ${oi + 1}`} value={option.text} readOnly={fixed}
                                       className={`flex-1 ${ui.input} py-1.5`}
                                       onChange={(e) => updateQuestion(question.key, (q) => ({
                                           ...q, options: q.options.map((o, i) => (i === oi ? { ...o, text: e.target.value } : o)),
                                       }))} />
                                {!fixed && question.options.length > LIMITS.options.min && (
                                    <button type="button" aria-label={`Remove option ${oi + 1}`} onClick={() => removeOption(question, oi)}
                                            className="text-sm font-semibold text-[#a62e3a] hover:underline">Remove</button>
                                )}
                            </div>
                        ))}
                        <div className="flex gap-3">
                            {!fixed && !coding && (
                                <button type="button" disabled={question.options.length >= LIMITS.options.max}
                                        onClick={() => updateQuestion(question.key, (q) => ({
                                            ...q, options: [...q.options, { key: nextKey(), text: "" }],
                                        }))}
                                        className={ui.buttonSecondary}>
                                    Add option
                                </button>
                            )}
                            {questions.length > 1 && (
                                <button type="button" aria-label={`Remove question ${n}`}
                                        onClick={() => setQuestions((all) => all.filter((q) => q.key !== question.key))}
                                        className={ui.buttonDanger}>
                                    Remove question
                                </button>
                            )}
                        </div>
                    </fieldset>
                );
            })}

            <button type="button" disabled={questions.length >= LIMITS.questionsMax}
                    onClick={() => setQuestions((all) => [...all, blankQuestion()])}
                    className={ui.buttonSecondary}>
                Add question
            </button>

            {problems.length > 0 && (
                <ul role="alert" className="list-disc rounded-lg bg-[#fee2e2] p-3 pl-8 text-sm text-[#991b1b]">
                    {problems.map((p) => <li key={p}>{p}</li>)}
                </ul>
            )}
            {serverError && <ErrorAlert error={serverError} />}

            <div>
                <button type="submit" disabled={saving}
                        className={ui.buttonPrimary}>
                    {submitLabel}
                </button>
            </div>
        </form>
    );
}

interface CodingFieldsProps {
    base: string;
    question: DraftQuestion;
    onStarterCode: (code: string) => void;
    onTestCase: (index: number, change: Partial<DraftTestCase>) => void;
    onAddTestCase: () => void;
    onRemoveTestCase: (index: number) => void;
}

/** A CODING question's parts: starter code, then test cases (stdin input -> expected stdout), sample or hidden. */
function CodingFields({ base, question, onStarterCode, onTestCase, onAddTestCase, onRemoveTestCase }: CodingFieldsProps) {
    const code = `mt-1 ${ui.input} font-mono text-sm`;
    return (
        <div className="space-y-3">
            <div>
                <label htmlFor={`${base}-starter`} className={ui.label}>Starter code</label>
                <textarea id={`${base}-starter`} value={question.starterCode} rows={6} spellCheck={false}
                          placeholder={"public class Main {\n    public static void main(String[] args) {\n    }\n}"}
                          onChange={(e) => onStarterCode(e.target.value)} className={code} />
                <p className={ui.muted}>Java. The class must be called Main. Learners start from this code.</p>
            </div>
            <p className={ui.muted}>
                Test cases: the input is sent to the program; it must print the expected output.
                Samples are shown to learners; hidden ones only run when they submit.
            </p>
            {question.testCases.map((testCase, ti) => (
                <fieldset key={testCase.key} className="space-y-2 rounded-lg border border-[#e2e8f0] p-3">
                    <legend className="px-1 text-sm font-semibold text-[#172554]">Test case {ti + 1}</legend>
                    <div className="grid gap-3 sm:grid-cols-2">
                        <div>
                            <label htmlFor={`${base}-t${testCase.key}-in`} className={ui.label}>Input</label>
                            <textarea id={`${base}-t${testCase.key}-in`} value={testCase.input} rows={2} spellCheck={false}
                                      onChange={(e) => onTestCase(ti, { input: e.target.value })} className={code} />
                        </div>
                        <div>
                            <label htmlFor={`${base}-t${testCase.key}-out`} className={ui.label}>Expected output</label>
                            <textarea id={`${base}-t${testCase.key}-out`} value={testCase.expectedOutput} rows={2} spellCheck={false}
                                      onChange={(e) => onTestCase(ti, { expectedOutput: e.target.value })} className={code} />
                        </div>
                    </div>
                    <div className="flex items-center justify-between">
                        <label className="flex items-center gap-2 text-sm text-[#334155]">
                            <input type="checkbox" checked={testCase.sample}
                                   onChange={(e) => onTestCase(ti, { sample: e.target.checked })} />
                            Sample (shown to learners)
                        </label>
                        {question.testCases.length > 1 && (
                            <button type="button" aria-label={`Remove test case ${ti + 1}`} onClick={() => onRemoveTestCase(ti)}
                                    className="text-sm font-semibold text-[#a62e3a] hover:underline">Remove</button>
                        )}
                    </div>
                </fieldset>
            ))}
            <button type="button" disabled={question.testCases.length >= LIMITS.testCasesMax} onClick={onAddTestCase}
                    className={ui.buttonSecondary}>
                Add test case
            </button>
        </div>
    );
}
