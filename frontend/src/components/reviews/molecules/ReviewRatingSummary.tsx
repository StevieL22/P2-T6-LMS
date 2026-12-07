import ReviewStars from "@/components/reviews/atoms/ReviewStars";
import { pluralReviews, reviewUi } from "@/components/reviews/review-ui";
import type { RatingSummary } from "@/types/review";

/** Molecule: big average, stars, count and a 5..1 star breakdown. */
export default function ReviewRatingSummary({ summary }: { summary: RatingSummary }) {
    const bars = [5, 4, 3, 2, 1];
    return (
        <section aria-label="Rating summary" className={`${reviewUi.card} flex flex-col gap-6 sm:flex-row sm:items-center`}>
            <div className="flex min-w-40 flex-col items-center text-center">
                <p className="text-5xl font-bold text-[#172554]" data-testid="average-rating">
                    {summary.averageRating.toFixed(1)}
                </p>
                <ReviewStars value={summary.averageRating} size="md" />
                <p className={`${reviewUi.muted} mt-1`} data-testid="review-count">{pluralReviews(summary.reviewCount)}</p>
            </div>
            <ul className="flex-1 space-y-1.5">
                {bars.map((star) => {
                    const count = summary.ratingCounts[String(star)] ?? 0;
                    const percent = summary.reviewCount === 0 ? 0 : Math.round((count / summary.reviewCount) * 100);
                    return (
                        <li key={star} className="flex items-center gap-3 text-sm" aria-label={`${star} stars: ${count}`}>
                            <span className="w-12 text-[#6d7688]">{star} star</span>
                            <span className="h-2.5 flex-1 overflow-hidden rounded-full bg-slate-100">
                                <span className="block h-full rounded-full bg-amber-400" style={{ width: `${percent}%` }} />
                            </span>
                            <span className="w-8 text-right text-[#6d7688]">{count}</span>
                        </li>
                    );
                })}
            </ul>
        </section>
    );
}
