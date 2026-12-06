import ReviewPill from "@/components/reviews/atoms/ReviewPill";
import type { FeedbackRequestStatus, FeedbackTrend } from "@/types/review-trainer-feedback";

/** Molecules: request status, "Needs attention" flag and trend arrow used on the trainer feedback screens. */
export function ReviewRequestStatusPill({ status }: { status: FeedbackRequestStatus }) {
    return status === "OPEN" ? <ReviewPill tone="green">Open</ReviewPill> : <ReviewPill tone="grey">Closed</ReviewPill>;
}

export function ReviewNeedsAttentionBadge() {
    return <ReviewPill tone="red">Needs attention</ReviewPill>;
}

export function ReviewTrendBadge({ trend, delta }: { trend: FeedbackTrend; delta: number | null }) {
    if (trend === "NONE" || delta === null) return <span className="text-muted" aria-label="No trend yet">-</span>;
    if (trend === "SAME") return <ReviewPill tone="grey" label="Same as the previous request">= 0.0</ReviewPill>;
    const up = trend === "UP";
    return (
        <ReviewPill tone={up ? "green" : "red"} label={`${up ? "Up" : "Down"} ${Math.abs(delta).toFixed(1)} on the previous request`}>
            {up ? "▲ +" : "▼ -"}{Math.abs(delta).toFixed(1)}
        </ReviewPill>
    );
}
