"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense } from "react";

import { ReviewErrorBox, ReviewLoading } from "@/components/reviews/molecules/ReviewStates";
import ReviewForm from "@/components/reviews/organisms/ReviewForm";
import { formatReviewDate, reviewUi } from "@/components/reviews/review-ui";
import ReviewRoleGate from "@/components/reviews/ReviewRoleGate";
import { useReviewQuery } from "@/components/reviews/useReviewQuery";
import { createReview, getEligibleEnrolments } from "@/services/review-service";
import type { ReviewRequest } from "@/types/review";

/** /reviews/new?enrolmentId=N - deep link other modules can use to send a learner straight to the form. */
export default function NewReviewPage() {
    return (
        <Suspense fallback={<ReviewLoading />}>
            <ReviewRoleGate roles={["LEARNER"]}>
                <NewReviewContent />
            </ReviewRoleGate>
        </Suspense>
    );
}

function BackLink() {
    return <Link href="/reviews" className={reviewUi.link}>Back to my reviews</Link>;
}

function NewReviewContent() {
    const router = useRouter();
    const enrolmentId = Number(useSearchParams().get("enrolmentId"));
    const { data, error, reload } = useReviewQuery("eligible", getEligibleEnrolments);

    if (error) return <ReviewErrorBox message={error.message} onRetry={reload} />;
    if (!data) return <ReviewLoading />;

    const enrolment = data.find((e) => e.enrolmentId === enrolmentId);
    if (!enrolment) {
        return <ReviewErrorBox message="We couldn't find this course in your enrolments."><BackLink /></ReviewErrorBox>;
    }
    if (enrolment.enrolmentStatus !== "COMPLETED") {
        return (
            <ReviewErrorBox message={`Finish ${enrolment.courseName} to leave a review.`}><BackLink /></ReviewErrorBox>
        );
    }
    if (enrolment.reviewId !== null) {
        return (
            <ReviewErrorBox message={`You have already reviewed ${enrolment.courseName}.`}>
                <Link href="/reviews" className={reviewUi.link}>See or edit your review</Link>
            </ReviewErrorBox>
        );
    }

    async function submit(values: ReviewRequest) {
        await createReview(enrolment!.enrolmentId, values);
        router.push(`/reviews?submitted=${encodeURIComponent(enrolment!.courseName)}`);
    }

    return (
        <div className="mx-auto max-w-2xl space-y-4">
            <BackLink />
            <section className={reviewUi.card} aria-labelledby="review-title">
                <p className={reviewUi.muted}>Write a review</p>
                <h1 id="review-title" className={reviewUi.heading}>{enrolment.courseName}</h1>
                <p className={`${reviewUi.muted} mb-5`}>
                    Trainer: {enrolment.trainerName} · Completed {formatReviewDate(enrolment.completedAt)}
                </p>
                <ReviewForm onSubmit={submit} onCancel={() => router.push("/reviews")} />
                <p className={`${reviewUi.muted} mt-4`}>An admin checks every review before it is shown on the course page.</p>
            </section>
        </div>
    );
}
