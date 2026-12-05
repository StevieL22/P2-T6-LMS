"use client";

import { useState } from "react";
import type { SyntheticEvent } from "react";

import ReviewStars from "@/components/reviews/atoms/ReviewStars";
import { reviewUi } from "@/components/reviews/review-ui";
import { getReviewErrorMessage } from "@/services/review-service";
import type { ReviewRequest } from "@/types/review";
import { MAX_COMMENT_LENGTH, MIN_COMMENT_LENGTH } from "@/types/review";

interface ReviewFormProps {
    initial?: ReviewRequest;
    submitLabel?: string;
    onSubmit: (values: ReviewRequest) => Promise<void>;
    onCancel?: () => void;
}

/**
 * Organism: clickable stars + comment with a character count. Same rules as the backend
 * (rating 1-5, comment 10-1000 characters). Submit stays disabled until a rating is picked.
 */
export default function ReviewForm({ initial, submitLabel = "Submit review", onSubmit, onCancel }: ReviewFormProps) {
    const [rating, setRating] = useState(initial?.rating ?? 0);
    const [comment, setComment] = useState(initial?.comment ?? "");
    const [fieldError, setFieldError] = useState<string | null>(null);
    const [serverError, setServerError] = useState<string | null>(null);
    const [submitting, setSubmitting] = useState(false);

    const length = comment.trim().length;

    async function handleSubmit(event: SyntheticEvent<HTMLFormElement>) {
        event.preventDefault();
        setServerError(null);
        if (length < MIN_COMMENT_LENGTH) {
            setFieldError(`Please write at least ${MIN_COMMENT_LENGTH} characters.`);
            return;
        }
        if (length > MAX_COMMENT_LENGTH) {
            setFieldError(`Please keep it under ${MAX_COMMENT_LENGTH} characters.`);
            return;
        }
        setFieldError(null);
        setSubmitting(true);
        try {
            await onSubmit({ rating, comment: comment.trim() });
        } catch (error) {
            setServerError(getReviewErrorMessage(error));
        } finally {
            setSubmitting(false);
        }
    }

    return (
        <form onSubmit={handleSubmit} noValidate className="space-y-4" aria-label="Review form">
            <div>
                <p className="mb-1 text-sm font-semibold text-[#20283a]">Your rating</p>
                <ReviewStars value={rating} onChange={setRating} size="lg" label="Your rating" />
            </div>
            <div>
                <label htmlFor="review-comment" className="mb-1 block text-sm font-semibold text-[#20283a]">
                    Your review
                </label>
                <textarea
                    id="review-comment"
                    rows={5}
                    maxLength={MAX_COMMENT_LENGTH}
                    value={comment}
                    onChange={(event) => setComment(event.target.value)}
                    placeholder="What did you like? What could be better?"
                    aria-invalid={Boolean(fieldError)}
                    aria-describedby="review-comment-help"
                    className={reviewUi.input}
                />
                <div id="review-comment-help" className="mt-1 flex justify-between text-xs text-[#6d7688]">
                    <span>At least {MIN_COMMENT_LENGTH} characters.</span>
                    <span data-testid="comment-count">{comment.length} / {MAX_COMMENT_LENGTH}</span>
                </div>
                {fieldError && <p className="mt-1 text-sm text-red-700">{fieldError}</p>}
            </div>
            {serverError && <p role="alert" className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-800">{serverError}</p>}
            <div className="flex gap-3">
                <button type="submit" className={reviewUi.primaryButton} disabled={rating === 0 || submitting}>
                    {submitting ? "Sending..." : submitLabel}
                </button>
                {onCancel && <button type="button" className={reviewUi.secondaryButton} onClick={onCancel}>Cancel</button>}
            </div>
        </form>
    );
}
