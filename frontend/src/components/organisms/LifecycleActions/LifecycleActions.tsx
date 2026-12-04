"use client";

import { useState } from "react";

import { ui } from "@/styles/assessment-ui";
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
                        className={ui.buttonPrimary}>
                    {label}
                </button>
            ))}
            {confirming ? (
                <>
                    <button type="button" onClick={() => onDelete()} className={ui.buttonDangerSolid}>
                        Yes, delete
                    </button>
                    <button type="button" onClick={() => setConfirming(false)} className={ui.buttonSecondary}>
                        Cancel
                    </button>
                </>
            ) : (
                <button type="button" onClick={() => setConfirming(true)} className={ui.buttonDanger}>
                    Delete
                </button>
            )}
        </div>
    );
}
