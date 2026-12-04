"use client";

import { useId, useState } from "react";
import type { FormEvent } from "react";

import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import { toApiError } from "@/services/assessment-service";
import { fromLocalInput, toLocalInput } from "@/services/assessment-routes";
import type { ApiError, Assessment, UpdateSettingsRequest } from "@/types/assessment";
import { LIMITS } from "@/types/assessment";

interface SettingsFormProps {
    assessment: Assessment;
    onSave: (settings: UpdateSettingsRequest) => Promise<void>;
}

/** Organism: max attempts, time limit and due date - changeable even while PUBLISHED (not the questions). */
export default function SettingsForm({ assessment, onSave }: SettingsFormProps) {
    const id = useId();
    const [maxAttempts, setMaxAttempts] = useState(String(assessment.maxAttempts));
    const [timeLimit, setTimeLimit] = useState(assessment.timeLimitMinutes === null ? "" : String(assessment.timeLimitMinutes));
    const [dueAt, setDueAt] = useState(toLocalInput(assessment.dueAt));
    const [problems, setProblems] = useState<string[]>([]);
    const [serverError, setServerError] = useState<ApiError | null>(null);
    const [saving, setSaving] = useState(false);

    function validate(): string[] {
        const found: string[] = [];
        const max = Number(maxAttempts);
        if (!Number.isInteger(max) || max < LIMITS.maxAttempts.min || max > LIMITS.maxAttempts.max) {
            found.push("Max attempts must be 1 to 10.");
        }
        const limit = Number(timeLimit);
        if (timeLimit.trim() && (!Number.isInteger(limit) || limit < LIMITS.timeLimitMinutes.min || limit > LIMITS.timeLimitMinutes.max)) {
            found.push("Time limit must be 1 to 600 minutes.");
        }
        return found;
    }

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        const found = validate();
        setProblems(found);
        setServerError(null);
        if (found.length) return;
        setSaving(true);
        try {
            await onSave({
                maxAttempts: Number(maxAttempts),
                timeLimitMinutes: timeLimit.trim() ? Number(timeLimit) : null,
                dueAt: fromLocalInput(dueAt),
            });
        } catch (error) {
            setServerError(toApiError(error));
        } finally {
            setSaving(false);
        }
    }

    return (
        <form onSubmit={handleSubmit} noValidate aria-label="Quiz settings" className="space-y-3 rounded-lg border border-gray-200 bg-white p-4">
            <h2 className="text-lg font-semibold">Settings</h2>
            <div className="grid gap-3 sm:grid-cols-3">
                <label htmlFor={`${id}-max`} className="text-sm font-medium">Max attempts
                    <input id={`${id}-max`} type="number" min={1} max={10} value={maxAttempts}
                           onChange={(e) => setMaxAttempts(e.target.value)} className="mt-1 w-full rounded border border-gray-300 p-2" />
                </label>
                <label htmlFor={`${id}-limit`} className="text-sm font-medium">Time limit (minutes)
                    <input id={`${id}-limit`} type="number" min={1} max={600} value={timeLimit} placeholder="No limit"
                           onChange={(e) => setTimeLimit(e.target.value)} className="mt-1 w-full rounded border border-gray-300 p-2" />
                </label>
                <label htmlFor={`${id}-due`} className="text-sm font-medium">Due date
                    <input id={`${id}-due`} type="datetime-local" value={dueAt}
                           onChange={(e) => setDueAt(e.target.value)} className="mt-1 w-full rounded border border-gray-300 p-2" />
                </label>
            </div>
            {problems.length > 0 && (
                <ul role="alert" className="list-disc pl-5 text-red-600">
                    {problems.map((p) => <li key={p}>{p}</li>)}
                </ul>
            )}
            {serverError && <ErrorAlert error={serverError} />}
            <button type="submit" disabled={saving} className="rounded bg-blue-700 px-4 py-2 font-semibold text-white disabled:opacity-60">
                Save settings
            </button>
        </form>
    );
}
