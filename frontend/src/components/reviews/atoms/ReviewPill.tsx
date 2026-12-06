import type { ReactNode } from "react";

const TONES = {
    navy: "bg-primary-soft text-primary",
    green: "bg-success-soft text-success",
    red: "bg-danger-soft text-danger",
    amber: "bg-warning-soft text-warning",
    grey: "bg-surface-subtle text-muted border border-border",
};

/** Atom: small rounded label (status, "Needs attention", trend). */
export default function ReviewPill({ tone = "navy", children, label }: { tone?: keyof typeof TONES; children: ReactNode; label?: string }) {
    return (
        <span aria-label={label} className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-bold ${TONES[tone]}`}>
            {children}
        </span>
    );
}
