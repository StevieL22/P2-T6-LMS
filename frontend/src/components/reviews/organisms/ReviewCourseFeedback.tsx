"use client";

import ReviewSegmented from "@/components/reviews/atoms/ReviewSegmented";
import ReviewCard from "@/components/reviews/molecules/ReviewCard";
import ReviewPagination from "@/components/reviews/molecules/ReviewPagination";
import ReviewRatingSummary from "@/components/reviews/molecules/ReviewRatingSummary";
import { ReviewEmpty } from "@/components/reviews/molecules/ReviewStates";
import { reviewUi } from "@/components/reviews/review-ui";
import type { PublicReview, RatingSummary, ReviewPage, ReviewSort } from "@/types/review";

interface ReviewCourseFeedbackProps {
    summary: RatingSummary;
    reviews: ReviewPage<PublicReview>;
    sort: ReviewSort;
    onSort: (sort: ReviewSort) => void;
    onPage: (page: number) => void;
}

const SORTS: { value: ReviewSort; label: string }[] = [
    { value: "newest", label: "Newest" },
    { value: "highest", label: "Highest" },
    { value: "lowest", label: "Lowest" },
];

/** Organism: rating summary + sortable, paginated list of approved reviews (course page and trainer view). */
export default function ReviewCourseFeedback({ summary, reviews, sort, onSort, onPage }: ReviewCourseFeedbackProps) {
    return (
        <div className="space-y-6">
            <ReviewRatingSummary summary={summary} />
            <section aria-label="Learner reviews" className="space-y-4">
                <div className="flex flex-wrap items-center justify-between gap-3">
                    <h2 className={reviewUi.sectionTitle}>What learners say</h2>
                    <ReviewSegmented label="Sort reviews" options={SORTS} value={sort} onChange={onSort} />
                </div>
                {reviews.content.length === 0 ? (
                    <ReviewEmpty title="No approved reviews yet.">Reviews appear here once an admin approves them.</ReviewEmpty>
                ) : (
                    reviews.content.map((review) => <ReviewCard key={review.reviewId} review={review} />)
                )}
                <ReviewPagination page={reviews.page} totalPages={reviews.totalPages} onPage={onPage} />
            </section>
        </div>
    );
}
