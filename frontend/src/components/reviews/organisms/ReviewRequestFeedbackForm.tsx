"use client";

import { useState } from "react";
import type { SyntheticEvent } from "react";

import { reviewUi } from "@/components/reviews/review-ui";
import { getReviewErrorMessage } from "@/services/review-service";
import type { FeedbackRequestCreate } from "@/types/review-trainer-feedback";
import { MAX_REQUEST_MESSAGE_LENGTH } from "@/types/review-trainer-feedback";

interface Props {
    courseId: number;
    onSubmit: (body: FeedbackRequestCreate) => Promise<void>;
    onCancel: () => void;
}

/** Organism: trainer's "Request feedback" form - optional message (max 500) and optional close date (end of that day). */
export default function ReviewRequestFeedbackForm({ courseId, onSubmit, onCancel }: Props) {
    const [message, setMessage] = useState("");
    const [date, setDate] = useState("");
    const [error, setError] = useState<string | null>(null);
    const [busy, setBusy] = useState(false);
    const idPrefix = `request-${courseId}`;

    async function handleSubmit(event: SyntheticEvent<HTMLFormElement>) {
        event.preventDefault();
        setError(null);
        const closesAt = date ? new Date(`${date}T23:59:00`) : null;
        if (closesAt && closesAt.getTime() <= Date.now()) {
            setError("The close date must be in the future.");
            return;
        }
        setBusy(true);
        try {
            await onSubmit({ courseId, message: message.trim() || null, closesAt: closesAt ? closesAt.toISOString() : null });
        } catch (e) {
            setError(getReviewErrorMessage(e));
            setBusy(false);
        }
    }

    return (
        <form onSubmit={handleSubmit} noValidate className="space-y-3 border-t border-border pt-3" aria-label="Request feedback form">
            <div>
                <label htmlFor={`${idPrefix}-message`} className="mb-1 block text-sm font-semibold text-text">Message to learners (optional)</label>
                <textarea id={`${idPrefix}-message`} rows={2} maxLength={MAX_REQUEST_MESSAGE_LENGTH} value={message}
                          onChange={(e) => setMessage(e.target.value)} className={reviewUi.input}
                          placeholder="For example: How was week 3? What should I change?" />
                <p className="mt-1 text-right text-xs text-muted" data-testid="request-message-count">
                    {message.length} / {MAX_REQUEST_MESSAGE_LENGTH}
                </p>
            </div>
            <div>
                <label htmlFor={`${idPrefix}-closes`} className="mb-1 block text-sm font-semibold text-text">Close date (optional)</label>
                <input id={`${idPrefix}-closes`} type="date" value={date} onChange={(e) => setDate(e.target.value)} className={`${reviewUi.input} max-w-xs`} />
            </div>
            {error && <p role="alert" className="rounded-lg bg-danger-soft px-3 py-2 text-sm text-danger">{error}</p>}
            <div className="flex gap-2">
                <button type="submit" className={reviewUi.primaryButton} disabled={busy}>{busy ? "Sending..." : "Send request"}</button>
                <button type="button" className={reviewUi.secondaryButton} onClick={onCancel}>Cancel</button>
            </div>
        </form>
    );
}
