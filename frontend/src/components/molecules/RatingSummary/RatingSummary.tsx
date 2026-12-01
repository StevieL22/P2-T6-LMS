import StarRating from "@/components/atoms/StarRating/StarRating";
import type { RatingSummary as RatingSummaryData } from "@/types/review";

interface RatingSummaryProps {
    summary: RatingSummaryData;
}

/** Molecule: average stars plus the number of approved reviews. */
export default function RatingSummary({ summary }: RatingSummaryProps) {
    if (summary.reviewCount === 0) {
        return <p className="text-gray-500">No reviews yet</p>;
    }

    return (
        <div className="flex items-center gap-2">
            <StarRating value={summary.averageRating} size="lg" />
            <span className="text-xl font-semibold">{summary.averageRating.toFixed(1)}</span>
            <span className="text-gray-500">
                ({summary.reviewCount} review{summary.reviewCount === 1 ? "" : "s"})
            </span>
        </div>
    );
}
