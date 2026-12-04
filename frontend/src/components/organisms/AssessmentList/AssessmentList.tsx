"use client";

import Link from "next/link";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import StatusBadge from "@/components/atoms/StatusBadge/StatusBadge";
import EmptyState from "@/components/molecules/EmptyState/EmptyState";
import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import { useAssessmentResource } from "@/hooks/useAssessmentResource";
import { listCourseAssessments } from "@/services/assessment-service";
import { useCurrentUser } from "@/services/assessment-session";

/**
 * Organism: a course's quizzes. Trainers/admins see every status and a "New quiz" link;
 * learners see only PUBLISHED and CLOSED quizzes (the backend filters them too).
 */
export default function AssessmentList({ courseId }: { courseId: number }) {
    const user = useCurrentUser();
    const isLearner = user.role === "LEARNER";
    const { loading, data, error, reload } = useAssessmentResource(
        `${courseId}:${user.userId}:${user.role}`, () => listCourseAssessments(courseId));

    return (
        <section aria-label="Quizzes" className="space-y-3">
            {!isLearner && (
                <Link href={`/assessments/course/${courseId}/new`}
                      className="inline-block rounded bg-blue-700 px-4 py-2 font-semibold text-white">
                    New quiz
                </Link>
            )}
            {loading && <LoadingIndicator label="Loading quizzes..." />}
            {error && <ErrorAlert error={error} onRetry={reload} />}
            {data && data.length === 0 && (
                <EmptyState message={isLearner ? "No quizzes available yet." : "No quizzes yet."} />
            )}
            {data?.map((quiz) => (
                <article key={quiz.id} className="rounded-lg border border-gray-200 bg-white p-4">
                    <div className="flex items-center justify-between gap-2">
                        <h3 className="text-lg font-semibold">
                            <Link href={`/assessments/${quiz.id}`} className="text-blue-800 hover:underline">{quiz.title}</Link>
                        </h3>
                        <StatusBadge status={quiz.status} />
                    </div>
                    <p className="text-sm text-gray-600">
                        {quiz.questionCount} question(s) · {quiz.totalPoints} point(s) · pass mark {quiz.passingScore}%
                        {quiz.timeLimitMinutes !== null && ` · ${quiz.timeLimitMinutes} min`}
                    </p>
                    <p className="text-sm text-gray-600">
                        {quiz.acceptingAttempts ? "Open for attempts" : "Not open for new attempts"}
                    </p>
                </article>
            ))}
        </section>
    );
}
