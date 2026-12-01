"use client";

import { useEffect, useState } from "react";

import ReviewCard from "@/components/molecules/ReviewCard/ReviewCard";
import RatingSummary from "@/components/molecules/RatingSummary/RatingSummary";
import ReviewForm from "@/components/organisms/ReviewForm/ReviewForm";
import type { ReviewFormValues } from "@/components/organisms/ReviewForm/ReviewForm";
import {
    DEMO_LEARNER_ID,
    MOCK_COURSES,
    mockEnrollmentsFor,
    mockReviewForEnrollment,
} from "@/services/mocks/reviews.mock";
import {
    createReview,
    getCourseReviews,
    getRatingSummary,
    getReviewErrorMessage,
} from "@/services/review-service";
import type { RatingSummary as RatingSummaryData, Review } from "@/types/review";

// M5 demo page (Sprint 1). Uses the demo learner and mock enrolments until
// M1 (logged-in user) and M4 (enrolments) are on develop.

export default function ReviewsPage() {
    const [courseId, setCourseId] = useState(MOCK_COURSES[0].courseId);
    const [summary, setSummary] = useState<RatingSummaryData | null>(null);
    const [reviews, setReviews] = useState<Review[]>([]);
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState<string | null>(null);
    const [message, setMessage] = useState<string | null>(null);

    const course = MOCK_COURSES.find((c) => c.courseId === courseId) ?? MOCK_COURSES[0];
    const enrollment = mockEnrollmentsFor(DEMO_LEARNER_ID).find((e) => e.courseId === courseId);
    const myReview = enrollment ? mockReviewForEnrollment(enrollment.enrollmentId) : undefined;

    // Bump to re-fetch after a review is submitted
    const [reloadKey, setReloadKey] = useState(0);

    useEffect(() => {
        let cancelled = false;
        Promise.all([getRatingSummary(courseId), getCourseReviews(courseId)])
            .then(([summaryData, page]) => {
                if (cancelled) return;
                setSummary(summaryData);
                setReviews(page.content);
                setLoadError(null);
            })
            .catch((error: unknown) => {
                if (!cancelled) setLoadError(getReviewErrorMessage(error));
            })
            .finally(() => {
                if (!cancelled) setLoading(false);
            });
        return () => {
            cancelled = true;
        };
    }, [courseId, reloadKey]);

    async function handleSubmit(values: ReviewFormValues) {
        if (!enrollment) return;
        await createReview(
            { enrollmentId: enrollment.enrollmentId, rating: values.rating, comment: values.comment },
            DEMO_LEARNER_ID,
        );
        setMessage("Thanks! Your review was submitted and will appear once an admin approves it.");
        setReloadKey((key) => key + 1);
    }

    function renderMyReview() {
        if (message) {
            return <p role="status" className="text-green-700">{message}</p>;
        }
        if (!enrollment) {
            return <p className="text-gray-600">Enrol in this course to leave a review.</p>;
        }
        if (!enrollment.completed) {
            return <p className="text-gray-600">Finish this course to leave a review.</p>;
        }
        if (myReview) {
            return (
                <p className="text-gray-600">
                    You already reviewed this course (status: {myReview.status.toLowerCase()}).
                </p>
            );
        }
        return <ReviewForm courseTitle={course.title} onSubmit={handleSubmit} />;
    }

    return (
        <main className="mx-auto max-w-3xl space-y-6">
            <h1 className="text-2xl font-bold">Course Reviews</h1>

            <label className="block">
                <span className="mr-2 font-medium">Course:</span>
                <select
                    aria-label="Course"
                    value={courseId}
                    onChange={(e) => {
                        setMessage(null);
                        setLoading(true);
                        setCourseId(Number(e.target.value));
                    }}
                    className="rounded border border-gray-300 p-2"
                >
                    {MOCK_COURSES.map((c) => (
                        <option key={c.courseId} value={c.courseId}>
                            {c.title}
                        </option>
                    ))}
                </select>
            </label>

            {loading && <p>Loading reviews...</p>}
            {loadError && <p role="alert" className="text-red-600">{loadError}</p>}

            {!loading && !loadError && summary && (
                <>
                    <RatingSummary summary={summary} />

                    <section aria-label="Your review">
                        <h2 className="mb-2 text-xl font-semibold">Your review</h2>
                        {renderMyReview()}
                    </section>

                    <section aria-label="Learner reviews" className="space-y-3">
                        <h2 className="text-xl font-semibold">What learners say</h2>
                        {reviews.length === 0 ? (
                            <p className="text-gray-500">No approved reviews yet.</p>
                        ) : (
                            reviews.map((review) => <ReviewCard key={review.reviewId} review={review} />)
                        )}
                    </section>
                </>
            )}
        </main>
    );
}
