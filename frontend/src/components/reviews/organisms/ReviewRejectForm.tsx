"use client";

import { useState } from "react";
import type { SyntheticEvent } from "react";

import { reviewUi } from "@/components/reviews/review-ui";
import { MAX_REASON_LENGTH, MIN_REASON_LENGTH } from "@/types/review";

interface ReviewRejectFormProps {
    onConfirm: (reason: string) => Promise<void>;
    onCancel: () => void;
}

/** Organism: admin types why a review is rejected (5-500 characters, shown to the learner). */
export default function ReviewRejectForm({ onConfirm, onCancel }: ReviewRejectFormProps) {
    const [reason, setReason] = useState("");
    const [error, setError] = useState<string | null>(null);
    const [busy, setBusy] = useState(false);

    async function handleSubmit(event: SyntheticEvent<HTMLFormElement>) {
        event.preventDefault();
        const trimmed = reason.trim();
        if (trimmed.length < MIN_REASON_LENGTH) {
            setError(`Please give a reason of at least ${MIN_REASON_LENGTH} characters.`);
            return;
        }
        setError(null);
        setBusy(true);
        try {
            await onConfirm(trimmed);
        } finally {
            setBusy(false);
        }
    }

    return (
        <form onSubmit={handleSubmit} noValidate className="mt-3 space-y-2 rounded-lg bg-slate-50 p-3" aria-label="Reject review">
            <label htmlFor="reject-reason" className="block text-sm font-semibold text-[#20283a]">
                Reason (the learner will see this)
            </label>
            <textarea id="reject-reason" rows={2} maxLength={MAX_REASON_LENGTH} value={reason}
                      onChange={(event) => setReason(event.target.value)} className={reviewUi.input}
                      aria-invalid={Boolean(error)} />
            {error && <p className="text-sm text-red-700">{error}</p>}
            <div className="flex gap-2">
                <button type="submit" className={reviewUi.dangerButton} disabled={busy}>Confirm reject</button>
                <button type="button" className={reviewUi.secondaryButton} onClick={onCancel}>Cancel</button>
            </div>
        </form>
    );
}
