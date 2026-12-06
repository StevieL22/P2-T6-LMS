"use client";

import { useState } from "react";
import type { SyntheticEvent } from "react";

import ReviewStars from "@/components/reviews/atoms/ReviewStars";
import { reviewUi } from "@/components/reviews/review-ui";
import { getReviewErrorMessage } from "@/services/review-service";
import type { FeedbackSubmission } from "@/types/review-trainer-feedback";
import { FEEDBACK_CATEGORIES, MAX_FEEDBACK_COMMENT_LENGTH } from "@/types/review-trainer-feedback";

type Ratings = Record<"overall" | "clarity" | "pace" | "helpfulness" | "engagement", number>;

/**
 * Organism: the learner's answer - overall stars (required), four optional category stars and an optional
 * comment with a counter. Same rules as the backend; Send stays disabled until "Overall" is picked.
 */
export default function ReviewTeachingFeedbackForm({ onSubmit }: { onSubmit: (values: FeedbackSubmission) => Promise<void> }) {
    const [ratings, setRatings] = useState<Ratings>({ overall: 0, clarity: 0, pace: 0, helpfulness: 0, engagement: 0 });
    const [comment, setComment] = useState("");
    const [error, setError] = useState<string | null>(null);
    const [submitting, setSubmitting] = useState(false);

    const pick = (key: keyof Ratings) => (value: number) => setRatings((r) => ({ ...r, [key]: value }));
    const orNull = (value: number) => (value > 0 ? value : null);

    async function handleSubmit(event: SyntheticEvent<HTMLFormElement>) {
        event.preventDefault();
        setError(null);
        setSubmitting(true);
        try {
            await onSubmit({
                overall: ratings.overall, clarity: orNull(ratings.clarity), pace: orNull(ratings.pace),
                helpfulness: orNull(ratings.helpfulness), engagement: orNull(ratings.engagement),
                comment: comment.trim() || null,
            });
        } catch (e) {
            setError(getReviewErrorMessage(e));
            setSubmitting(false);
        }
    }

    return (
        <form onSubmit={handleSubmit} noValidate className="space-y-5" aria-label="Teaching feedback form">
            <div>
                <p className="mb-1 text-sm font-semibold text-text">Overall <span className="text-danger">*</span></p>
                <ReviewStars value={ratings.overall} onChange={pick("overall")} size="lg" label="Overall" />
            </div>
            <div className="grid gap-4 sm:grid-cols-2">
                {FEEDBACK_CATEGORIES.map(({ key, label }) => (
                    <div key={key}>
                        <p className="mb-1 text-sm font-semibold text-text">{label} <span className={reviewUi.muted}>(optional)</span></p>
                        <ReviewStars value={ratings[key]} onChange={pick(key)} label={label} />
                    </div>
                ))}
            </div>
            <div>
                <label htmlFor="feedback-comment" className="mb-1 block text-sm font-semibold text-text">Comment (optional)</label>
                <textarea id="feedback-comment" rows={4} maxLength={MAX_FEEDBACK_COMMENT_LENGTH} value={comment}
                          onChange={(e) => setComment(e.target.value)} className={reviewUi.input}
                          placeholder="What helps you learn? What could be better?" />
                <p className="mt-1 text-right text-xs text-muted" data-testid="feedback-comment-count">
                    {comment.length} / {MAX_FEEDBACK_COMMENT_LENGTH}
                </p>
            </div>
            {error && <p role="alert" className="rounded-lg bg-danger-soft px-3 py-2 text-sm text-danger">{error}</p>}
            <button type="submit" className={reviewUi.primaryButton} disabled={ratings.overall === 0 || submitting}>
                {submitting ? "Sending..." : "Send feedback"}
            </button>
        </form>
    );
}
