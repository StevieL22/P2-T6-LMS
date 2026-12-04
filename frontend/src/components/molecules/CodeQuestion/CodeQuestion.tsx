"use client";

import { useId, useState } from "react";

import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import { runSamples, toApiError } from "@/services/assessment-service";
import { ui } from "@/styles/assessment-ui";
import type { ApiError, QuestionView, RunSamplesResponse } from "@/types/assessment";
import { LIMITS } from "@/types/assessment";

interface CodeQuestionProps {
    attemptId: number;
    question: QuestionView;
    /** 1-based, for the "1. prompt" label. */
    number: number;
    code: string;
    onChange: (code: string) => void;
}

const LANGUAGE_NAMES: Record<string, string> = { JAVA: "Java" };

const OUTCOME_NOTES: Record<string, string> = {
    TIMEOUT: "Took too long (time limit).",
    RUNTIME_ERROR: "The program crashed.",
    OUTPUT_LIMIT: "Printed too much output.",
};

/**
 * Molecule (learner): a CODING question - the samples, a code box (starts with the starter code) and
 * "Run samples", which runs the code against the SAMPLE tests only. Hidden tests are only counted here;
 * the server runs them when the attempt is submitted.
 */
export default function CodeQuestion({ attemptId, question, number, code, onChange }: CodeQuestionProps) {
    const id = useId();
    const [running, setRunning] = useState(false);
    const [run, setRun] = useState<RunSamplesResponse | null>(null);
    const [error, setError] = useState<ApiError | null>(null);
    const samples = question.sampleTests ?? [];
    const hidden = question.hiddenTestCount ?? 0;

    async function runCode() {
        setRunning(true);
        setError(null);
        try {
            setRun(await runSamples(attemptId, question.id, code));
        } catch (err) {
            setRun(null);
            setError(toApiError(err));
        } finally {
            setRunning(false);
        }
    }

    return (
        <div role="group" aria-label={`${number}. ${question.prompt} (${question.points} point${question.points === 1 ? "" : "s"})`}
             className={`space-y-3 ${ui.card}`}>
            <div className="flex flex-wrap items-start justify-between gap-2">
                <p className="font-medium text-[#172554]">{number}. {question.prompt}</p>
                <span className={`${ui.pill} ${ui.pillBlue}`}>{LANGUAGE_NAMES[question.language ?? ""] ?? question.language}</span>
            </div>

            {samples.map((sample, i) => (
                <div key={i} className="grid gap-2 text-sm sm:grid-cols-2">
                    <div>
                        <p className={ui.muted}>{`Sample ${i + 1} input`}</p>
                        <pre className="overflow-x-auto rounded-md bg-[#f8fafc] p-2 font-mono">{sample.input}</pre>
                    </div>
                    <div>
                        <p className={ui.muted}>Expected output</p>
                        <pre className="overflow-x-auto rounded-md bg-[#f8fafc] p-2 font-mono">{sample.expectedOutput}</pre>
                    </div>
                </div>
            ))}
            {hidden > 0 && (
                <p className={ui.muted}>{`${hidden} hidden test${hidden === 1 ? "" : "s"} also run when you submit.`}</p>
            )}

            <div>
                <label htmlFor={`${id}-code`} className={ui.label}>Your code</label>
                <textarea id={`${id}-code`} value={code} rows={12} spellCheck={false} maxLength={LIMITS.codeMax}
                          onChange={(e) => onChange(e.target.value)}
                          onKeyDown={(e) => {
                              // Tab inserts 4 spaces instead of leaving the box.
                              if (e.key !== "Tab" || e.shiftKey) return;
                              e.preventDefault();
                              const box = e.currentTarget;
                              const { selectionStart, selectionEnd } = box;
                              onChange(`${code.slice(0, selectionStart)}    ${code.slice(selectionEnd)}`);
                              requestAnimationFrame(() => box.setSelectionRange(selectionStart + 4, selectionStart + 4));
                          }}
                          className={`mt-1 ${ui.input} font-mono text-sm`} />
            </div>

            <div className="flex items-center gap-3">
                <button type="button" onClick={runCode} disabled={running || !code.trim()} className={ui.buttonSecondary}>
                    Run samples
                </button>
                {running && <span className={ui.muted}>Running...</span>}
            </div>

            {error && <ErrorAlert error={error} />}
            {run && !run.compiled && (
                <div className="rounded-lg border border-[#fecaca] bg-[#fee2e2] p-3 text-sm text-[#991b1b]">
                    <p className="font-semibold">Compile error</p>
                    <pre className="mt-1 overflow-x-auto whitespace-pre-wrap font-mono">{run.compileError}</pre>
                </div>
            )}
            {run?.compiled && (
                <ul aria-label="Sample results" className="space-y-2">
                    {run.results.map((result) => (
                        <li key={result.number} className="rounded-lg border border-[#e2e8f0] p-3 text-sm">
                            <p className={result.passed ? "font-semibold text-[#166534]" : "font-semibold text-[#991b1b]"}>
                                {`Sample ${result.number}: ${result.passed ? "Passed" : "Failed"}`}
                            </p>
                            {OUTCOME_NOTES[result.outcome] && <p className={ui.muted}>{OUTCOME_NOTES[result.outcome]}</p>}
                            {!result.passed && (
                                <>
                                    <p className={ui.muted}>Your output</p>
                                    <pre className="overflow-x-auto rounded-md bg-[#f8fafc] p-2 font-mono">{result.actualOutput || "(nothing)"}</pre>
                                </>
                            )}
                        </li>
                    ))}
                </ul>
            )}
        </div>
    );
}
