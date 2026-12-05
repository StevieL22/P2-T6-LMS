"use client";

import Link from "next/link";
import { useState } from "react";

import ReviewStars from "@/components/reviews/atoms/ReviewStars";
import ReviewStatusBadge from "@/components/reviews/atoms/ReviewStatusBadge";
import ReviewForm from "@/components/reviews/organisms/ReviewForm";
import { formatReviewDate, reviewUi } from "@/components/reviews/review-ui";
import { deleteReview, getReviewErrorMessage, updateReview } from "@/services/review-service";
import type { Review, ReviewRequest } from "@/types/review";

interface ReviewMyReviewCardProps {
    review: Review;
    /** called after an edit or delete so the page can reload its lists */
    onChanged: (message: string) => void;
}

/** Organism: one of my reviews with its status (and the reason if rejected), Edit and Delete. */
export default function ReviewMyReviewCard({ review, onChanged }: ReviewMyReviewCardProps) {
    const [mode, setMode] = useState<"view" | "edit" | "delete">("view");
    const [error, setError] = useState<string | null>(null);

    async function save(values: ReviewRequest) {
        await updateReview(review.reviewId, values);
        setMode("view");
        onChanged("Your changes were saved. The review is pending approval again.");
    }

    async function remove() {
        try {
            await deleteReview(review.reviewId);
            onChanged(`Your review of ${review.courseName} was deleted.`);
        } catch (e) {
            setError(getReviewErrorMessage(e));
        }
    }

    return (
        <article className={reviewUi.card} aria-label={`My review of ${review.courseName}`}>
            <div className="flex flex-wrap items-start justify-between gap-2">
                <div>
                    <h3 className="font-semibold text-[#172554]">
                        <Link href={`/reviews/course/${review.courseId}`} className="hover:underline">{review.courseName}</Link>
                    </h3>
                    <p className={reviewUi.muted}>Written {formatReviewDate(review.createdAt)}</p>
                </div>
                <ReviewStatusBadge status={review.status} />
            </div>

            {mode === "edit" ? (
                <div className="mt-4">
                    <ReviewForm initial={{ rating: review.rating, comment: review.comment }} submitLabel="Save changes"
                                onSubmit={save} onCancel={() => setMode("view")} />
                </div>
            ) : (
                <>
                    <div className="mt-3"><ReviewStars value={review.rating} size="sm" /></div>
                    <p className="mt-2 whitespace-pre-line text-[#20283a]">{review.comment}</p>
                    {review.status === "REJECTED" && review.rejectionReason && (
                        <p className="mt-3 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-800">
                            <span className="font-semibold">Reason: </span>{review.rejectionReason}
                        </p>
                    )}
                    {review.status === "PENDING" && (
                        <p className={`${reviewUi.muted} mt-3`}>Waiting for an admin to approve it.</p>
                    )}
                    {error && <p role="alert" className="mt-2 text-sm text-red-700">{error}</p>}
                    {mode === "delete" ? (
                        <div className="mt-4 flex flex-wrap items-center gap-2 rounded-lg bg-slate-50 p-3">
                            <span className="text-sm text-[#20283a]">Delete this review?</span>
                            <button type="button" className={reviewUi.dangerButton} onClick={remove}>Yes, delete</button>
                            <button type="button" className={reviewUi.secondaryButton} onClick={() => setMode("view")}>Keep it</button>
                        </div>
                    ) : (
                        <div className="mt-4 flex gap-2">
                            <button type="button" className={reviewUi.secondaryButton} onClick={() => setMode("edit")}>Edit</button>
                            <button type="button" className={reviewUi.dangerButton} onClick={() => setMode("delete")}>Delete</button>
                        </div>
                    )}
                </>
            )}
        </article>
    );
}
