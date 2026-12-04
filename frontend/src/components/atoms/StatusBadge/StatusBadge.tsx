import type { AssessmentStatus } from "@/types/assessment";

const STYLES: Record<AssessmentStatus, { label: string; className: string }> = {
    DRAFT: { label: "Draft", className: "bg-gray-100 text-gray-800" },
    PUBLISHED: { label: "Published", className: "bg-green-100 text-green-800" },
    CLOSED: { label: "Closed", className: "bg-amber-100 text-amber-800" },
    ARCHIVED: { label: "Archived", className: "bg-slate-200 text-slate-700" },
};

/** Atom: a quiz's lifecycle status as a coloured label. */
export default function StatusBadge({ status }: { status: AssessmentStatus }) {
    const style = STYLES[status];
    return <span className={`rounded px-2 py-0.5 text-xs font-semibold ${style.className}`}>{style.label}</span>;
}
