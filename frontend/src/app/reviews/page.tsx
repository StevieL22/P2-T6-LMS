"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useEffect, useState } from "react";

import ReviewEnrolmentCard from "@/components/reviews/molecules/ReviewEnrolmentCard";
import ReviewFeedbackRequestCard from "@/components/reviews/molecules/ReviewFeedbackRequestCard";
import { ReviewEmpty, ReviewErrorBox, ReviewLoading } from "@/components/reviews/molecules/ReviewStates";
import ReviewMyReviewCard from "@/components/reviews/organisms/ReviewMyReviewCard";
import { reviewUi } from "@/components/reviews/review-ui";
import { useReviewSession } from "@/components/reviews/ReviewSession";
import ReviewSignIn from "@/components/reviews/ReviewSignIn";
import { useReviewQuery } from "@/components/reviews/useReviewQuery";
import { getEligibleEnrolments, getMyReviews } from "@/services/review-service";
import { getMyFeedbackRequests } from "@/services/review-trainer-feedback-service";

const HOME_BY_ROLE = { ADMIN: "/reviews/moderation", TRAINER: "/reviews/trainer" } as const;

/** /reviews: the learner's review home; admins and trainers are sent to their own screen. */
export default function ReviewsHomePage() {
    return (
        <Suspense fallback={<ReviewLoading />}>
            <ReviewsHomeContent />
        </Suspense>
    );
}

function ReviewsHomeContent() {
    const { viewer } = useReviewSession();
    const router = useRouter();
    const target = viewer && viewer.role !== "LEARNER" ? HOME_BY_ROLE[viewer.role] : null;

    useEffect(() => {
        if (target) router.replace(target);
    }, [target, router]);

    if (!viewer) return <ReviewSignIn reason="Sign in to review the courses you have completed." />;
    if (target) return <Link href={target} className={reviewUi.link}>Open your review page</Link>;
    return <LearnerHome />;
}

function LearnerHome() {
    const params = useSearchParams();
    const submitted = params.get("submitted");
    const [message, setMessage] = useState<string | null>(null);
    const { data, error, loading, reload } = useReviewQuery("learner-home",
        () => Promise.all([getEligibleEnrolments(), getMyReviews()]));

    if (error) return <ReviewErrorBox message={error.message} onRetry={reload} />;
    if (!data) return <ReviewLoading label="Loading your courses..." />;

    const [enrolments, myReviews] = data;
    const toReview = enrolments.filter((e) => e.canReview);
    const inProgress = enrolments.filter((e) => e.enrolmentStatus !== "COMPLETED");
    const notice = message ?? (submitted ? `Thanks! Your review of ${submitted} is pending approval.` : null);

    return (
        <div className="space-y-8" aria-busy={loading}>
            <div>
                <h1 className={reviewUi.heading}>My reviews</h1>
                <p className={reviewUi.muted}>Tell other learners what you thought of the courses you finished.</p>
            </div>
            {notice && (
                <p role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 font-medium text-emerald-800">
                    {notice}
                </p>
            )}

            <LearnerFeedbackRequests />

            <section aria-labelledby="can-review" className="space-y-3">
                <h2 id="can-review" className={reviewUi.sectionTitle}>Courses you can review</h2>
                {toReview.length === 0 ? (
                    <ReviewEmpty title="Nothing to review right now.">When you complete a course it will appear here.</ReviewEmpty>
                ) : (
                    <div className="grid gap-4 sm:grid-cols-2">
                        {toReview.map((e) => <ReviewEnrolmentCard key={e.enrolmentId} enrolment={e} />)}
                    </div>
                )}
            </section>

            <section aria-labelledby="already-reviewed" className="space-y-3">
                <h2 id="already-reviewed" className={reviewUi.sectionTitle}>Already reviewed</h2>
                {myReviews.length === 0 ? (
                    <ReviewEmpty title="You haven't written any reviews yet." />
                ) : (
                    myReviews.map((review) => (
                        <ReviewMyReviewCard key={`${review.reviewId}-${review.updatedAt}`} review={review}
                                            onChanged={(text) => { setMessage(text); reload(); }} />
                    ))
                )}
            </section>

            {inProgress.length > 0 && (
                <section aria-labelledby="in-progress" className="space-y-3">
                    <h2 id="in-progress" className={reviewUi.sectionTitle}>Still in progress</h2>
                    <div className="grid gap-4 sm:grid-cols-2">
                        {inProgress.map((e) => <ReviewEnrolmentCard key={e.enrolmentId} enrolment={e} />)}
                    </div>
                </section>
            )}
        </div>
    );
}

/** Open trainer feedback requests for the learner's courses (hidden when there are none or they fail to load). */
function LearnerFeedbackRequests() {
    const { data } = useReviewQuery("learner-feedback-requests", getMyFeedbackRequests);
    if (!data || data.length === 0) return null;
    return (
        <section aria-labelledby="feedback-requests" className="space-y-3">
            <h2 id="feedback-requests" className={reviewUi.sectionTitle}>Feedback requests</h2>
            <p className={reviewUi.muted}>Your trainer asked how the teaching is going. Your answers are anonymous to your trainer.</p>
            <div className="grid gap-4 sm:grid-cols-2">
                {data.map((request) => <ReviewFeedbackRequestCard key={request.requestId} request={request} />)}
            </div>
        </section>
    );
}
