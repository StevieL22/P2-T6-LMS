import { ui } from "@/styles/assessment-ui";
import type { AssessmentStatus } from "@/types/assessment";

const STYLES: Record<AssessmentStatus, { label: string; className: string }> = {
    DRAFT: { label: "Draft", className: ui.pillGray },
    PUBLISHED: { label: "Published", className: ui.pillGreen },
    CLOSED: { label: "Closed", className: ui.pillAmber },
    ARCHIVED: { label: "Archived", className: ui.pillBlue },
};

/** Atom: a quiz's lifecycle status as a small pill. */
export default function StatusBadge({ status }: { status: AssessmentStatus }) {
    const style = STYLES[status];
    return <span className={`${ui.pill} ${style.className}`}>{style.label}</span>;
}
