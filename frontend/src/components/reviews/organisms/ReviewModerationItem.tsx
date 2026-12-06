"use client";

import Link from "next/link";
import { useState } from "react";

import ReviewStars from "@/components/reviews/atoms/ReviewStars";
import ReviewStatusBadge from "@/components/reviews/atoms/ReviewStatusBadge";
import ReviewRejectForm from "@/components/reviews/organisms/ReviewRejectForm";
import { formatReviewDate, reviewUi } from "@/components/reviews/review-ui";
import { approveReview, getReviewErrorMessage, rejectReview } from "@/services/review-service";
import type { Review } from "@/types/review";

interface ReviewModerationItemProps {
    review: Review;
    onDone: (message: string) => void;
}

/** Organism: one review in the admin queue with Approve / Reject (with a reason). */
export default function ReviewModerationItem({ review, onDone }: ReviewModerationItemProps) {
    const [rejecting, setRejecting] = useState(false);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);

    async function run(action: () => Promise<unknown>, message: string) {
        setBusy(true);
        setError(null);
        try {
            await action();
            onDone(message);
        } catch (e) {
            setError(getReviewErrorMessage(e));
            setBusy(false);
        }
    }

    return (
        <article className={reviewUi.card} aria-label={`Review of ${review.courseName} by ${review.reviewerName}`}>
            <div className="flex flex-wrap items-start justify-between gap-2">
                <div>
                    <h3 className="font-semibold text-[#172554]">{review.courseName}</h3>
                    <p className={reviewUi.muted}>
                        {review.reviewerName} · {formatReviewDate(review.createdAt)} ·{" "}
                        <Link href={`/reviews/course/${review.courseId}`} className={reviewUi.link}>Course page</Link>
                    </p>
                </div>
                <ReviewStatusBadge status={review.status} />
            </div>
            <div className="mt-3"><ReviewStars value={review.rating} size="sm" /></div>
            <p className="mt-2 whitespace-pre-line text-[#20283a]">{review.comment}</p>
            {review.rejectionReason && (
                <p className="mt-2 text-sm text-red-700"><span className="font-semibold">Reason: </span>{review.rejectionReason}</p>
            )}
            {error && <p role="alert" className="mt-2 text-sm text-red-700">{error}</p>}
            {review.status === "PENDING" && !rejecting && (
                <div className="mt-4 flex gap-2">
                    <button type="button" className={reviewUi.primaryButton} disabled={busy}
                            onClick={() => run(() => approveReview(review.reviewId), `Approved ${review.reviewerName}'s review of ${review.courseName}.`)}>
                        Approve
                    </button>
                    <button type="button" className={reviewUi.dangerButton} disabled={busy} onClick={() => setRejecting(true)}>
                        Reject
                    </button>
                </div>
            )}
            {rejecting && (
                <ReviewRejectForm
                    onCancel={() => setRejecting(false)}
                    onConfirm={(reason) => run(() => rejectReview(review.reviewId, reason),
                        `Rejected ${review.reviewerName}'s review of ${review.courseName}.`)}
                />
            )}
        </article>
    );
}
