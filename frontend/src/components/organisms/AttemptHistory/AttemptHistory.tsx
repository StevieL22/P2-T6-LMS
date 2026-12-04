"use client";

import Link from "next/link";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import PassFailBadge from "@/components/atoms/PassFailBadge/PassFailBadge";
import EmptyState from "@/components/molecules/EmptyState/EmptyState";
import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import { useAssessmentResource } from "@/hooks/useAssessmentResource";
import { formatDate } from "@/services/assessment-routes";
import { getMyAttempts } from "@/services/assessment-service";
import { useCurrentUser } from "@/services/assessment-session";
import type { AttemptResult } from "@/types/assessment";

/** The learner's attempts as a table, each linking to its result (no loading of its own). */
export function AttemptHistoryTable({ assessmentId, attempts }: { assessmentId: number; attempts: AttemptResult[] }) {
    if (attempts.length === 0) return <EmptyState message="You have not attempted this quiz yet." />;
    return (
        <table className="w-full text-left text-sm">
            <thead>
                <tr><th>Attempt</th><th>Status</th><th>Score</th><th>Result</th><th>Submitted</th><th /></tr>
            </thead>
            <tbody>
                {attempts.map((attempt) => (
                    <tr key={attempt.attemptId} className="border-t border-gray-100">
                        <td>{`Attempt ${attempt.attemptNumber}`}</td>
                        <td>{attempt.status.replace("_", " ").toLowerCase()}</td>
                        <td>{attempt.score === null ? "-" : `${attempt.score}%`}</td>
                        <td><PassFailBadge passed={attempt.passed} /></td>
                        <td>{formatDate(attempt.submittedAt)}</td>
                        <td>
                            <Link href={`/assessments/${assessmentId}/results/${attempt.attemptId}`} className="text-blue-700 underline">
                                View result
                            </Link>
                        </td>
                    </tr>
                ))}
            </tbody>
        </table>
    );
}

/** Organism (learner): loads my attempts at one quiz and shows them. */
export default function AttemptHistory({ assessmentId }: { assessmentId: number }) {
    const user = useCurrentUser();
    const { loading, data, error, reload } = useAssessmentResource(
        `${assessmentId}:${user.userId}`, () => getMyAttempts(assessmentId));

    return (
        <section aria-label="My attempts" className="space-y-2">
            <h2 className="text-lg font-semibold">My attempts</h2>
            {loading && <LoadingIndicator label="Loading your attempts..." />}
            {error && <ErrorAlert error={error} onRetry={reload} />}
            {data && <AttemptHistoryTable assessmentId={assessmentId} attempts={data} />}
        </section>
    );
}
