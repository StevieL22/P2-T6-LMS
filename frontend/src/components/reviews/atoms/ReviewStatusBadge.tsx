import type { ReviewStatus } from "@/types/review";

const STYLES: Record<ReviewStatus, string> = {
    PENDING: "bg-amber-50 text-amber-800 ring-amber-200",
    APPROVED: "bg-emerald-50 text-emerald-700 ring-emerald-200",
    REJECTED: "bg-red-50 text-red-700 ring-red-200",
};

const LABELS: Record<ReviewStatus, string> = { PENDING: "Pending", APPROVED: "Approved", REJECTED: "Rejected" };

/** Atom: pill badge for a review status. */
export default function ReviewStatusBadge({ status }: { status: ReviewStatus }) {
    return (
        <span className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-semibold ring-1 ${STYLES[status]}`}>
            {LABELS[status]}
        </span>
    );
}
