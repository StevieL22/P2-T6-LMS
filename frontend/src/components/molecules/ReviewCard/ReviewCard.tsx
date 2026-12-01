import StarRating from "@/components/atoms/StarRating/StarRating";
import type { Review } from "@/types/review";

interface ReviewCardProps {
    review: Review;
}

/** Molecule: one review with stars, date and comment. */
export default function ReviewCard({ review }: ReviewCardProps) {
    const date = new Date(review.createdAt).toLocaleDateString("en-US", {
        year: "numeric",
        month: "short",
        day: "numeric",
        timeZone: "UTC",
    });

    return (
        <article className="rounded-lg border border-gray-200 bg-white p-4" aria-label="Course review">
            <div className="flex items-center justify-between">
                <StarRating value={review.rating} size="sm" />
                <time className="text-sm text-gray-500" dateTime={review.createdAt}>
                    {date}
                </time>
            </div>
            {review.comment ? (
                <p className="mt-2 text-gray-800">{review.comment}</p>
            ) : (
                <p className="mt-2 italic text-gray-400">No written comment</p>
            )}
        </article>
    );
}
