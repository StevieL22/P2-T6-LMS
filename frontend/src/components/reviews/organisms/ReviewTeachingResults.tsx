import ReviewCategoryBar from "@/components/reviews/atoms/ReviewCategoryBar";
import ReviewStars from "@/components/reviews/atoms/ReviewStars";
import { ReviewRequestStatusPill } from "@/components/reviews/molecules/ReviewFeedbackBadges";
import { formatReviewDate, reviewUi } from "@/components/reviews/review-ui";
import type { TeachingFeedback } from "@/types/review-trainer-feedback";
import { FEEDBACK_CATEGORIES } from "@/types/review-trainer-feedback";

/**
 * Organism: one feedback request as the trainer sees it - ANONYMOUS. Below the minimum (3) answers only the
 * count is shown ("Waiting for more responses (n/3)"), so a single learner can never be recognised.
 */
export default function ReviewTeachingResults({ feedback }: { feedback: TeachingFeedback }) {
    const plural = `${feedback.responseCount} response${feedback.responseCount === 1 ? "" : "s"}`;
    return (
        <article aria-label={`Feedback request ${feedback.requestId}`} className={`${reviewUi.card} space-y-4`}>
            <header className="flex flex-wrap items-start justify-between gap-2">
                <div>
                    <h3 className="font-semibold text-primary">{feedback.courseName}</h3>
                    <p className={reviewUi.muted}>
                        Asked {formatReviewDate(feedback.opensAt)}
                        {feedback.closedAt ? ` - closed ${formatReviewDate(feedback.closedAt)}`
                            : feedback.closesAt ? ` - open until ${formatReviewDate(feedback.closesAt)}` : ""}
                    </p>
                    {feedback.message && <p className="mt-1 text-sm italic text-text-secondary">&ldquo;{feedback.message}&rdquo;</p>}
                </div>
                <ReviewRequestStatusPill status={feedback.status} />
            </header>

            {!feedback.resultsAvailable || !feedback.averages ? (
                <p className="rounded-lg border border-dashed border-border bg-surface-subtle px-4 py-3 text-sm text-text-secondary">
                    Waiting for more responses ({feedback.responseCount}/{feedback.minimumResponses})
                    <span className="block text-xs text-muted">
                        Results appear from {feedback.minimumResponses} answers, so no learner can be identified.
                    </span>
                </p>
            ) : (
                <div className="grid gap-6 md:grid-cols-[auto_1fr]">
                    <div className="text-center md:pr-6">
                        <p className="text-5xl font-bold text-primary">{feedback.averages.overall?.toFixed(1)}</p>
                        <ReviewStars value={feedback.averages.overall ?? 0} size="sm" />
                        <p className={reviewUi.muted}>{plural}</p>
                    </div>
                    <div className="space-y-2">
                        {FEEDBACK_CATEGORIES.map(({ key, label }) => (
                            <ReviewCategoryBar key={key} label={label} value={feedback.averages?.[key] ?? null} />
                        ))}
                    </div>
                    {feedback.comments.length > 0 && (
                        <div className="md:col-span-2">
                            <h4 className="mb-2 text-sm font-semibold text-text">Anonymous comments</h4>
                            <ul aria-label="Anonymous comments" className="space-y-2">
                                {feedback.comments.map((comment, i) => (
                                    <li key={i} className="rounded-lg bg-surface-subtle px-3 py-2 text-sm text-text-secondary">{comment}</li>
                                ))}
                            </ul>
                        </div>
                    )}
                </div>
            )}
        </article>
    );
}
