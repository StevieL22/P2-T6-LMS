"use client";

import { useState } from "react";

import type { Assessment, AssessmentStatus, LifecycleAction } from "@/types/assessment";

interface LifecycleActionsProps {
    assessment: Assessment;
    onAction: (action: LifecycleAction) => void | Promise<void>;
    onDelete: () => void | Promise<void>;
}

/** Only the moves the backend allows from each status: DRAFT->publish, PUBLISHED->close/archive, CLOSED->reopen/archive. */
const ALLOWED: Record<AssessmentStatus, { action: LifecycleAction; label: string }[]> = {
    DRAFT: [{ action: "publish", label: "Publish" }],
    PUBLISHED: [{ action: "close", label: "Close" }, { action: "archive", label: "Archive" }],
    CLOSED: [{ action: "reopen", label: "Reopen" }, { action: "archive", label: "Archive" }],
    ARCHIVED: [],
};

/** Organism: status buttons plus a soft delete that asks for confirmation first (no browser pop-up). */
export default function LifecycleActions({ assessment, onAction, onDelete }: LifecycleActionsProps) {
    const [confirming, setConfirming] = useState(false);

    return (
        <div className="flex flex-wrap gap-2">
            {ALLOWED[assessment.status].map(({ action, label }) => (
                <button key={action} type="button" onClick={() => onAction(action)}
                        className="rounded bg-blue-700 px-3 py-1 font-semibold text-white">
                    {label}
                </button>
            ))}
            {confirming ? (
                <>
                    <button type="button" onClick={() => onDelete()} className="rounded bg-red-700 px-3 py-1 font-semibold text-white">
                        Yes, delete
                    </button>
                    <button type="button" onClick={() => setConfirming(false)} className="rounded border border-gray-300 px-3 py-1">
                        Cancel
                    </button>
                </>
            ) : (
                <button type="button" onClick={() => setConfirming(true)} className="rounded border border-red-300 px-3 py-1 text-red-700">
                    Delete
                </button>
            )}
        </div>
    );
}
