import ReviewStars from "@/components/reviews/atoms/ReviewStars";
import { formatReviewDate, reviewUi } from "@/components/reviews/review-ui";
import type { PublicReview } from "@/types/review";

/** Molecule: one approved review on a course page. */
export default function ReviewCard({ review }: { review: PublicReview }) {
    return (
        <article className={reviewUi.card} aria-label={`Review by ${review.reviewerName}`}>
            <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-3">
                    <span className="flex h-9 w-9 items-center justify-center rounded-full bg-[#e8edf8] text-sm font-bold text-[#243b73]"
                          aria-hidden="true">
                        {review.reviewerName.charAt(0)}
                    </span>
                    <div>
                        <p className="font-semibold text-[#20283a]">{review.reviewerName}</p>
                        <p className={reviewUi.muted}>{formatReviewDate(review.createdAt)}</p>
                    </div>
                </div>
                <ReviewStars value={review.rating} size="sm" />
            </div>
            <p className="mt-3 whitespace-pre-line text-[#20283a]">{review.comment}</p>
        </article>
    );
}
