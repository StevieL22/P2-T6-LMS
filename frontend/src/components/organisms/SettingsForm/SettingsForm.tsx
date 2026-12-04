"use client";

import { useId, useState } from "react";
import type { FormEvent } from "react";

import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import { fromLocalInput, toLocalInput } from "@/services/assessment-routes";
import { toApiError } from "@/services/assessment-service";
import { ui } from "@/styles/assessment-ui";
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
        <form onSubmit={handleSubmit} noValidate aria-label="Quiz settings" className={`space-y-4 ${ui.card}`}>
            <h2 className={ui.sectionTitle}>Settings</h2>
            <div className="grid gap-3 sm:grid-cols-3">
                <label htmlFor={`${id}-max`} className={ui.label}>Max attempts
                    <input id={`${id}-max`} type="number" min={1} max={10} value={maxAttempts}
                           onChange={(e) => setMaxAttempts(e.target.value)} className={`mt-1 ${ui.input}`} />
                </label>
                <label htmlFor={`${id}-limit`} className={ui.label}>Time limit (minutes)
                    <input id={`${id}-limit`} type="number" min={1} max={600} value={timeLimit} placeholder="No limit"
                           onChange={(e) => setTimeLimit(e.target.value)} className={`mt-1 ${ui.input}`} />
                </label>
                <label htmlFor={`${id}-due`} className={ui.label}>Due date
                    <input id={`${id}-due`} type="datetime-local" value={dueAt}
                           onChange={(e) => setDueAt(e.target.value)} className={`mt-1 ${ui.input}`} />
                </label>
            </div>
            {problems.length > 0 && (
                <ul role="alert" className="list-disc rounded-lg bg-[#fee2e2] p-3 pl-8 text-sm text-[#991b1b]">
                    {problems.map((p) => <li key={p}>{p}</li>)}
                </ul>
            )}
            {serverError && <ErrorAlert error={serverError} />}
            <button type="submit" disabled={saving} className={ui.buttonPrimary}>
                Save settings
            </button>
        </form>
    );
}
