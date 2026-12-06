"use client";

import { useState } from "react";

import { ReviewEmpty, ReviewErrorBox, ReviewLoading } from "@/components/reviews/molecules/ReviewStates";
import ReviewRequestFeedbackForm from "@/components/reviews/organisms/ReviewRequestFeedbackForm";
import ReviewTeachingResults from "@/components/reviews/organisms/ReviewTeachingResults";
import { formatReviewDate, reviewUi } from "@/components/reviews/review-ui";
import ReviewRoleGate from "@/components/reviews/ReviewRoleGate";
import { useReviewQuery } from "@/components/reviews/useReviewQuery";
import { getReviewErrorMessage } from "@/services/review-service";
import {
    closeFeedbackRequest,
    getMyTeachingFeedback,
    getTrainerFeedbackCourses,
    requestTeachingFeedback,
} from "@/services/review-trainer-feedback-service";
import type { TrainerFeedbackCourse } from "@/types/review-trainer-feedback";

/** /reviews/teaching - trainer: ask own learners for feedback and read the ANONYMOUS results. */
export default function TeachingFeedbackPage() {
    return (
        <ReviewRoleGate roles={["TRAINER"]}>
            <TeachingFeedback />
        </ReviewRoleGate>
    );
}

function TeachingFeedback() {
    const [notice, setNotice] = useState<string | null>(null);
    const { data, error, loading, reload } = useReviewQuery("teaching-feedback",
        () => Promise.all([getTrainerFeedbackCourses(), getMyTeachingFeedback()]));

    if (error) return <ReviewErrorBox message={error.message} onRetry={reload} />;
    if (!data) return <ReviewLoading label="Loading your teaching feedback..." />;
    const [courses, requests] = data;
    const done = (text: string) => { setNotice(text); reload(); };

    return (
        <div className="space-y-8" aria-busy={loading}>
            <div>
                <h1 className={reviewUi.heading}>My teaching feedback</h1>
                <p className={reviewUi.muted}>
                    Private: only you (and admins) see this. Answers are anonymous and shown from 3 responses.
                </p>
            </div>
            {notice && (
                <p role="status" className="rounded-xl border border-success bg-success-soft px-4 py-3 font-medium text-success">{notice}</p>
            )}

            <section aria-labelledby="tf-courses" className="space-y-3">
                <h2 id="tf-courses" className={reviewUi.sectionTitle}>Ask your learners</h2>
                {courses.length === 0 ? <ReviewEmpty title="You have no courses yet." /> : (
                    <div className="grid gap-4 md:grid-cols-2">
                        {courses.map((course) => <CourseRequestCard key={course.courseId} course={course} onDone={done} />)}
                    </div>
                )}
            </section>

            <section aria-labelledby="tf-results" className="space-y-3">
                <h2 id="tf-results" className={reviewUi.sectionTitle}>Results</h2>
                {requests.length === 0 ? (
                    <ReviewEmpty title="No feedback requests yet.">Use &ldquo;Request feedback&rdquo; on a course to start.</ReviewEmpty>
                ) : requests.map((feedback) => <ReviewTeachingResults key={feedback.requestId} feedback={feedback} />)}
            </section>
        </div>
    );
}

function CourseRequestCard({ course, onDone }: { course: TrainerFeedbackCourse; onDone: (notice: string) => void }) {
    const [open, setOpen] = useState(false);
    const [error, setError] = useState<string | null>(null);

    async function close(requestId: number) {
        setError(null);
        try {
            await closeFeedbackRequest(requestId);
            onDone(`Feedback request for ${course.courseName} closed.`);
        } catch (e) {
            setError(getReviewErrorMessage(e));
        }
    }

    return (
        <article aria-label={course.courseName} className={`${reviewUi.card} space-y-3`}>
            <h3 className="font-semibold text-primary">{course.courseName}</h3>
            {course.openRequestId ? (
                <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="text-sm font-semibold text-success">
                        Feedback request open
                        {course.openRequestClosesAt && <span className="font-normal text-muted"> until {formatReviewDate(course.openRequestClosesAt)}</span>}
                    </p>
                    <button type="button" className={reviewUi.secondaryButton} onClick={() => close(course.openRequestId as number)}>
                        Close request
                    </button>
                </div>
            ) : open ? (
                <ReviewRequestFeedbackForm courseId={course.courseId} onCancel={() => setOpen(false)} onSubmit={async (body) => {
                    await requestTeachingFeedback(body);
                    setOpen(false);
                    onDone(`Feedback requested for ${course.courseName}. Its learners have been notified.`);
                }} />
            ) : (
                <button type="button" className={reviewUi.primaryButton} onClick={() => setOpen(true)}>Request feedback</button>
            )}
            {error && <p role="alert" className="text-sm text-danger">{error}</p>}
        </article>
    );
}
