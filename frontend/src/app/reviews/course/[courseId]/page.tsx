"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { Suspense, useState } from "react";

import { ReviewErrorBox, ReviewLoading } from "@/components/reviews/molecules/ReviewStates";
import ReviewCourseFeedback from "@/components/reviews/organisms/ReviewCourseFeedback";
import { reviewUi } from "@/components/reviews/review-ui";
import { useReviewSession } from "@/components/reviews/ReviewSession";
import { useReviewQuery } from "@/components/reviews/useReviewQuery";
import { getCourseReviews, getEligibleEnrolments, getRatingSummary } from "@/services/review-service";
import type { ReviewSort } from "@/types/review";

const PAGE_SIZE = 5;

/** /reviews/course/[courseId] - public course reviews page (M2/M4 link here). */
export default function CourseReviewsPage() {
    return (
        <Suspense fallback={<ReviewLoading />}>
            <CourseReviewsContent />
        </Suspense>
    );
}

function CourseReviewsContent() {
    const courseId = Number(useParams<{ courseId: string }>().courseId);
    const [sort, setSort] = useState<ReviewSort>("newest");
    const [page, setPage] = useState(0);
    const { data, error, reload } = useReviewQuery(`course-${courseId}-${sort}-${page}`,
        () => Promise.all([getRatingSummary(courseId), getCourseReviews(courseId, sort, page, PAGE_SIZE)]));

    if (error) {
        return (
            <ReviewErrorBox message={error.status === 404 ? "This course does not exist." : error.message}
                            onRetry={error.status === 404 ? undefined : reload} />
        );
    }
    if (!data) return <ReviewLoading label="Loading reviews..." />;
    const [summary, reviews] = data;

    return (
        <div className="space-y-6">
            <div className="flex flex-wrap items-end justify-between gap-3">
                <div>
                    <p className={reviewUi.muted}>Course reviews</p>
                    <h1 className={reviewUi.heading}>{summary.courseName}</h1>
                </div>
                <LeaveReviewLink courseId={courseId} />
            </div>
            <ReviewCourseFeedback summary={summary} reviews={reviews} sort={sort}
                                  onSort={(next) => { setSort(next); setPage(0); }} onPage={setPage} />
        </div>
    );
}

/** "Leave a review" only for a signed-in learner who completed this course and has not reviewed it. */
function LeaveReviewLink({ courseId }: { courseId: number }) {
    const { viewer } = useReviewSession();
    if (viewer?.role !== "LEARNER") return null;
    return <LearnerLeaveReviewLink courseId={courseId} />;
}

function LearnerLeaveReviewLink({ courseId }: { courseId: number }) {
    const { data } = useReviewQuery("eligible", getEligibleEnrolments);
    const enrolment = data?.find((e) => e.courseId === courseId && e.canReview);
    if (!enrolment) return null;
    return (
        <Link href={`/reviews/new?enrolmentId=${enrolment.enrolmentId}`} className={reviewUi.primaryButton}>
            Leave a review
        </Link>
    );
}
