"use client";

import Link from "next/link";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import StatusBadge from "@/components/atoms/StatusBadge/StatusBadge";
import EmptyState from "@/components/molecules/EmptyState/EmptyState";
import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import StatCard from "@/components/molecules/StatCard/StatCard";
import { useAssessmentResource } from "@/hooks/useAssessmentResource";
import { getAssessmentAttempts, listCourseAssessments } from "@/services/assessment-service";
import { useCurrentUser } from "@/services/assessment-session";
import { ui } from "@/styles/assessment-ui";
import type { AssessmentSummary } from "@/types/assessment";

/**
 * Total attempts over the course's quizzes, for the trainer's "Attempts" card. There is no
 * "count" endpoint, so it asks each non-draft quiz for one page of size 1 and adds up totalElements.
 * null = could not count (the card then shows "-"; the list itself still works).
 */
async function countAttempts(quizzes: AssessmentSummary[]): Promise<number | null> {
    try {
        const pages = await Promise.all(quizzes
            .filter((quiz) => quiz.status !== "DRAFT")
            .map((quiz) => getAssessmentAttempts(quiz.id, 0, 1)));
        return pages.reduce((sum, page) => sum + page.totalElements, 0);
    } catch {
        return null;
    }
}

/**
 * Organism: a course's quizzes. Trainers/admins see stat cards, every status and a "New quiz" link;
 * learners see only PUBLISHED and CLOSED quizzes (the backend filters them too).
 */
export default function AssessmentList({ courseId }: { courseId: number }) {
    const user = useCurrentUser();
    const isLearner = user.role === "LEARNER";
    const { loading, data, error, reload } = useAssessmentResource(
        `${courseId}:${user.userId}:${user.role}`, () => listCourseAssessments(courseId));
    const attemptCount = useAssessmentResource(
        `${courseId}:${user.userId}:${user.role}:${data ? data.length : "-"}:attempts`,
        () => (!isLearner && data ? countAttempts(data) : Promise.resolve(null)));

    return (
        <section aria-label="Quizzes" className="space-y-4">
            {!isLearner && data && (
                <div className="grid grid-cols-2 gap-4 md:grid-cols-4">
                    <StatCard label="Total quizzes" value={data.length} />
                    <StatCard label="Published" value={data.filter((q) => q.status === "PUBLISHED").length} />
                    <StatCard label="Drafts" value={data.filter((q) => q.status === "DRAFT").length} />
                    <StatCard label="Attempts" value={attemptCount.data ?? "-"} />
                </div>
            )}
            <div className="flex flex-wrap items-center justify-between gap-3">
                <h2 className={ui.sectionTitle}>Quizzes</h2>
                {!isLearner && (
                    <Link href={`/assessments/course/${courseId}/new`} className={ui.buttonPrimary}>New quiz</Link>
                )}
            </div>
            {loading && <LoadingIndicator label="Loading quizzes..." />}
            {error && <ErrorAlert error={error} onRetry={reload} />}
            {data && data.length === 0 && (
                <EmptyState message={isLearner ? "No quizzes available yet." : "No quizzes yet."} />
            )}
            {data?.map((quiz) => (
                <article key={quiz.id} className={`${ui.card} space-y-2`}>
                    <div className="flex items-center justify-between gap-2">
                        <h3 className="text-lg font-semibold">
                            <Link href={`/assessments/${quiz.id}`} className="text-[#172554] hover:text-[#243b73] hover:underline">
                                {quiz.title}
                            </Link>
                        </h3>
                        <StatusBadge status={quiz.status} />
                    </div>
                    <p className={ui.muted}>
                        {quiz.questionCount} question(s) · {quiz.totalPoints} point(s) · pass mark {quiz.passingScore}%
                        {quiz.timeLimitMinutes !== null && ` · ${quiz.timeLimitMinutes} min`}
                    </p>
                    <p className={`text-sm font-medium ${quiz.acceptingAttempts ? "text-[#166534]" : "text-[#64748b]"}`}>
                        {quiz.acceptingAttempts ? "Open for attempts" : "Not open for new attempts"}
                    </p>
                </article>
            ))}
        </section>
    );
}
