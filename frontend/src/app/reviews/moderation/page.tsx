"use client";

import { useState } from "react";

import ReviewSegmented from "@/components/reviews/atoms/ReviewSegmented";
import ReviewPagination from "@/components/reviews/molecules/ReviewPagination";
import ReviewStatCard from "@/components/reviews/molecules/ReviewStatCard";
import { ReviewEmpty, ReviewErrorBox, ReviewLoading } from "@/components/reviews/molecules/ReviewStates";
import ReviewModerationItem from "@/components/reviews/organisms/ReviewModerationItem";
import { reviewUi } from "@/components/reviews/review-ui";
import ReviewRoleGate from "@/components/reviews/ReviewRoleGate";
import { useReviewQuery } from "@/components/reviews/useReviewQuery";
import { getModerationQueue, getModerationStats } from "@/services/review-service";
import type { ReviewStatusFilter } from "@/types/review";

const FILTERS: { value: ReviewStatusFilter; label: string }[] = [
    { value: "PENDING", label: "Pending" },
    { value: "APPROVED", label: "Approved" },
    { value: "REJECTED", label: "Rejected" },
    { value: "ALL", label: "All" },
];

const PAGE_SIZE = 10;

/** /reviews/moderation - admin queue: stat cards, status filter, approve / reject with a reason. */
export default function ModerationPage() {
    return (
        <ReviewRoleGate roles={["ADMIN"]}>
            <ModerationContent />
        </ReviewRoleGate>
    );
}

function ModerationContent() {
    const [status, setStatus] = useState<ReviewStatusFilter>("PENDING");
    const [page, setPage] = useState(0);
    const [message, setMessage] = useState<string | null>(null);
    const { data, error, loading, reload } = useReviewQuery(`moderation-${status}-${page}`,
        () => Promise.all([getModerationStats(), getModerationQueue(status, page, PAGE_SIZE)]));

    if (error) return <ReviewErrorBox message={error.message} onRetry={reload} />;
    if (!data) return <ReviewLoading label="Loading the moderation queue..." />;
    const [stats, queue] = data;

    function done(text: string) {
        setMessage(text);
        reload();
    }

    return (
        <div className="space-y-6" aria-busy={loading}>
            <div>
                <h1 className={reviewUi.heading}>Review moderation</h1>
                <p className={reviewUi.muted}>Approved reviews appear on the course page; rejected ones go back to the learner with your reason.</p>
            </div>
            <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
                <ReviewStatCard label="Pending" value={stats.pending} tone="amber" />
                <ReviewStatCard label="Approved" value={stats.approved} tone="green" />
                <ReviewStatCard label="Rejected" value={stats.rejected} tone="red" />
                <ReviewStatCard label="Total" value={stats.total} />
            </div>
            {message && (
                <p role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 font-medium text-emerald-800">
                    {message}
                </p>
            )}
            <ReviewSegmented label="Filter by status" options={FILTERS} value={status}
                             onChange={(next) => { setStatus(next); setPage(0); setMessage(null); }} />
            <section aria-label="Moderation queue" className="space-y-4">
                {queue.content.length === 0 ? (
                    <ReviewEmpty title={status === "PENDING" ? "All caught up - no reviews waiting." : "No reviews here."} />
                ) : (
                    queue.content.map((review) => <ReviewModerationItem key={`${review.reviewId}-${review.status}`} review={review} onDone={done} />)
                )}
            </section>
            <ReviewPagination page={queue.page} totalPages={queue.totalPages} onPage={setPage} />
        </div>
    );
}
