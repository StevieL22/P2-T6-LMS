"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { Suspense, useState } from "react";

import { ReviewErrorBox, ReviewLoading } from "@/components/reviews/molecules/ReviewStates";
import ReviewTeachingFeedbackForm from "@/components/reviews/organisms/ReviewTeachingFeedbackForm";
import { reviewUi } from "@/components/reviews/review-ui";
import ReviewRoleGate from "@/components/reviews/ReviewRoleGate";
import { useReviewQuery } from "@/components/reviews/useReviewQuery";
import { getMyFeedbackRequests, submitTeachingFeedback } from "@/services/review-trainer-feedback-service";

/** /reviews/feedback/[requestId] - a learner answers their trainer's feedback request (anonymous to the trainer). */
export default function FeedbackAnswerPage() {
    return (
        <ReviewRoleGate roles={["LEARNER"]}>
            <Suspense fallback={<ReviewLoading />}>
                <FeedbackAnswerContent />
            </Suspense>
        </ReviewRoleGate>
    );
}

function FeedbackAnswerContent() {
    const params = useParams<{ requestId: string }>();
    const requestId = Number(params.requestId);
    const [thanks, setThanks] = useState<string | null>(null);
    const { data, error, reload } = useReviewQuery(`feedback-request-${requestId}`, getMyFeedbackRequests);

    const back = <Link href="/reviews" className={reviewUi.link}>Back to my reviews</Link>;
    if (thanks) {
        return (
            <div className="space-y-4">
                <p role="status" className="rounded-xl border border-success bg-success-soft px-4 py-3 font-medium text-success">{thanks}</p>
                {back}
            </div>
        );
    }
    if (error) return <ReviewErrorBox message={error.message} onRetry={reload} />;
    if (!data) return <ReviewLoading label="Loading the feedback request..." />;

    const request = data.find((r) => r.requestId === requestId);
    if (!request) return <ReviewErrorBox message="This feedback request is closed or not for you.">{back}</ReviewErrorBox>;
    if (request.answered) {
        return <div className={`${reviewUi.card} space-y-3`}><p className="font-medium">You have already answered this request. Thank you!</p>{back}</div>;
    }

    return (
        <div className="space-y-6">
            <div>
                <h1 className={reviewUi.heading}>Rate the teaching in {request.courseName}</h1>
                <p className={reviewUi.muted}>
                    Trainer: {request.trainerName}. Your answers are anonymous to your trainer: they only see averages and
                    comments once at least 3 learners have answered.
                </p>
                {request.message && <p className="mt-2 text-sm italic text-text-secondary">&ldquo;{request.message}&rdquo;</p>}
            </div>
            <section className={reviewUi.card}>
                <ReviewTeachingFeedbackForm onSubmit={async (values) => {
                    const result = await submitTeachingFeedback(requestId, values);
                    setThanks(result.message);
                }} />
            </section>
            {back}
        </div>
    );
}
