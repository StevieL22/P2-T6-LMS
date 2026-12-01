"use client";

import { useState } from "react";
import type { FormEvent } from "react";

import StarRating from "@/components/atoms/StarRating/StarRating";
import { getReviewErrorMessage } from "@/services/review-service";
import { MAX_COMMENT_LENGTH, MAX_RATING, MIN_RATING } from "@/types/review";

export interface ReviewFormValues {
    rating: number;
    comment: string;
}

interface ReviewFormProps {
    courseTitle: string;
    onSubmit: (values: ReviewFormValues) => Promise<void>;
}

/** Organism: rating + comment form with client-side checks and API error display. */
export default function ReviewForm({ courseTitle, onSubmit }: ReviewFormProps) {
    const [rating, setRating] = useState(0);
    const [comment, setComment] = useState("");
    const [error, setError] = useState<string | null>(null);
    const [submitting, setSubmitting] = useState(false);

    function validate(): string | null {
        if (rating < MIN_RATING || rating > MAX_RATING) {
            return "Please choose a rating from 1 to 5 stars.";
        }
        if (comment.length > MAX_COMMENT_LENGTH) {
            return `Comments can be at most ${MAX_COMMENT_LENGTH} characters.`;
        }
        return null;
    }

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        const problem = validate();
        if (problem) {
            setError(problem);
            return;
        }

        setError(null);
        setSubmitting(true);
        try {
            await onSubmit({ rating, comment: comment.trim() });
        } catch (err) {
            setError(getReviewErrorMessage(err));
        } finally {
            setSubmitting(false);
        }
    }

    return (
        <form onSubmit={handleSubmit} noValidate aria-label="Review form" className="space-y-3 rounded-lg border border-gray-200 bg-white p-4">
            <h3 className="text-lg font-semibold">Review {courseTitle}</h3>

            <StarRating value={rating} onChange={setRating} label="Your rating" />

            <label htmlFor="review-comment" className="block text-sm font-medium">
                Comment (optional)
            </label>
            <textarea
                id="review-comment"
                value={comment}
                onChange={(e) => setComment(e.target.value)}
                rows={4}
                className="w-full rounded border border-gray-300 p-2"
                placeholder="What did you like? What could be better?"
            />
            <p className={`text-sm ${comment.length > MAX_COMMENT_LENGTH ? "text-red-600" : "text-gray-500"}`}>
                {comment.length}/{MAX_COMMENT_LENGTH}
            </p>

            {error && (
                <p role="alert" className="text-red-600">
                    {error}
                </p>
            )}

            <button
                type="submit"
                disabled={submitting}
                className="rounded bg-blue-700 px-4 py-2 font-semibold text-white disabled:opacity-60"
            >
                {submitting ? "Submitting..." : "Submit review"}
            </button>
        </form>
    );
}
