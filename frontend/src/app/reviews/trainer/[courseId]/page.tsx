"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { Suspense, useState } from "react";

import { ReviewErrorBox, ReviewLoading } from "@/components/reviews/molecules/ReviewStates";
import ReviewCourseFeedback from "@/components/reviews/organisms/ReviewCourseFeedback";
import { reviewUi } from "@/components/reviews/review-ui";
import ReviewRoleGate from "@/components/reviews/ReviewRoleGate";
import { useReviewQuery } from "@/components/reviews/useReviewQuery";
import { getTrainerCourseFeedback } from "@/services/review-service";
import type { ReviewSort } from "@/types/review";

/** /reviews/trainer/[courseId] - one course's feedback; another trainer's course -> 403 message. */
export default function TrainerCourseFeedbackPage() {
    return (
        <Suspense fallback={<ReviewLoading />}>
            <ReviewRoleGate roles={["TRAINER", "ADMIN"]}>
                <TrainerCourseContent />
            </ReviewRoleGate>
        </Suspense>
    );
}

function TrainerCourseContent() {
    const courseId = Number(useParams<{ courseId: string }>().courseId);
    const [sort, setSort] = useState<ReviewSort>("newest");
    const [page, setPage] = useState(0);
    const { data, error, reload } = useReviewQuery(`trainer-${courseId}-${sort}-${page}`,
        () => getTrainerCourseFeedback(courseId, sort, page, 5));

    const back = <Link href="/reviews/trainer" className={reviewUi.link}>Back to my courses</Link>;
    if (error) {
        return <ReviewErrorBox message={error.message} onRetry={error.status === 403 || error.status === 404 ? undefined : reload}>{back}</ReviewErrorBox>;
    }
    if (!data) return <ReviewLoading label="Loading feedback..." />;

    return (
        <div className="space-y-6">
            {back}
            <div>
                <p className={reviewUi.muted}>Course feedback</p>
                <h1 className={reviewUi.heading}>{data.summary.courseName}</h1>
            </div>
            <ReviewCourseFeedback summary={data.summary} reviews={data.reviews} sort={sort}
                                  onSort={(next) => { setSort(next); setPage(0); }} onPage={setPage} />
        </div>
    );
}
