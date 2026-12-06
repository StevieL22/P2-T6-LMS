"use client";

import Link from "next/link";

import ReviewStars from "@/components/reviews/atoms/ReviewStars";
import { ReviewEmpty, ReviewErrorBox, ReviewLoading } from "@/components/reviews/molecules/ReviewStates";
import { pluralReviews, reviewUi } from "@/components/reviews/review-ui";
import ReviewRoleGate from "@/components/reviews/ReviewRoleGate";
import { useReviewSession } from "@/components/reviews/ReviewSession";
import { useReviewQuery } from "@/components/reviews/useReviewQuery";
import { getTrainerCourses } from "@/services/review-service";

/** /reviews/trainer - rating summary of each of the trainer's own courses (admins see every course). */
export default function TrainerFeedbackPage() {
    return (
        <ReviewRoleGate roles={["TRAINER", "ADMIN"]}>
            <TrainerCourses />
        </ReviewRoleGate>
    );
}

function TrainerCourses() {
    const { viewer } = useReviewSession();
    const { data, error, reload } = useReviewQuery("trainer-courses", getTrainerCourses);

    if (error) return <ReviewErrorBox message={error.message} onRetry={reload} />;
    if (!data) return <ReviewLoading label="Loading your courses..." />;

    return (
        <div className="space-y-6">
            <div>
                <h1 className={reviewUi.heading}>{viewer?.role === "ADMIN" ? "All course feedback" : "Feedback on my courses"}</h1>
                <p className={reviewUi.muted}>Only approved reviews are counted.</p>
            </div>
            {data.length === 0 ? (
                <ReviewEmpty title="You have no courses yet." />
            ) : (
                <div className="grid gap-4 sm:grid-cols-2">
                    {data.map((course) => (
                        <Link key={course.courseId} href={`/reviews/trainer/${course.courseId}`}
                              aria-label={`${course.courseName}: ${course.averageRating.toFixed(1)} from ${pluralReviews(course.reviewCount)}`}
                              className={`${reviewUi.card} block transition hover:border-[#243b73]`}>
                            <h2 className="font-semibold text-[#172554]">{course.courseName}</h2>
                            <div className="mt-2 flex items-center gap-3">
                                <span className="text-3xl font-bold text-[#172554]">{course.averageRating.toFixed(1)}</span>
                                <ReviewStars value={course.averageRating} size="sm" />
                            </div>
                            <p className={reviewUi.muted}>{pluralReviews(course.reviewCount)}</p>
                        </Link>
                    ))}
                </div>
            )}
        </div>
    );
}
