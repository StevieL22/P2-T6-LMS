"use client";

import { useState } from "react";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import PassFailBadge from "@/components/atoms/PassFailBadge/PassFailBadge";
import EmptyState from "@/components/molecules/EmptyState/EmptyState";
import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import { useAssessmentResource } from "@/hooks/useAssessmentResource";
import { formatDate } from "@/services/assessment-routes";
import { getAssessmentAttempts } from "@/services/assessment-service";
import { useCurrentUser } from "@/services/assessment-session";
import { ui } from "@/styles/assessment-ui";

interface AttemptsTableProps {
    assessmentId: number;
    pageSize?: number;
}

/** Organism (course trainer / admin): every learner's attempts, newest first, one page at a time. */
export default function AttemptsTable({ assessmentId, pageSize = 20 }: AttemptsTableProps) {
    const user = useCurrentUser();
    const [page, setPage] = useState(0);
    const { loading, data, error, reload } = useAssessmentResource(
        `${assessmentId}:${page}:${pageSize}:${user.userId}:${user.role}`,
        () => getAssessmentAttempts(assessmentId, page, pageSize));

    if (loading) return <LoadingIndicator label="Loading attempts..." />;
    if (error) return <ErrorAlert error={error} onRetry={reload} />;
    if (!data || data.totalElements === 0) return <EmptyState message="No attempts yet." />;

    const totalPages = Math.max(data.totalPages, 1);
    return (
        <div className="space-y-3">
            <div className="overflow-x-auto rounded-lg border border-[#e2e8f0]">
                <table className={ui.table}>
                    <thead>
                        <tr>{["Learner", "Attempt", "Status", "Score", "Result", "Submitted"].map((h) => (
                            <th key={h} className={ui.th}>{h}</th>
                        ))}</tr>
                    </thead>
                    <tbody>
                        {data.content.map((attempt) => (
                            <tr key={attempt.attemptId} className={ui.row}>
                                <td className={`${ui.td} font-semibold text-[#172554]`}>{`Learner #${attempt.userId}`}</td>
                                <td className={ui.td}>{attempt.attemptNumber}</td>
                                <td className={`${ui.td} capitalize`}>{attempt.status.replace("_", " ").toLowerCase()}</td>
                                <td className={ui.td}>{attempt.score === null ? "-" : `${attempt.score}%`}</td>
                                <td className={ui.td}><PassFailBadge passed={attempt.passed} /></td>
                                <td className={ui.td}>{formatDate(attempt.submittedAt)}</td>
                            </tr>
                        ))}
                    </tbody>
                </table>
            </div>
            <div className="flex items-center gap-3">
                <button type="button" disabled={data.page === 0} onClick={() => setPage(data.page - 1)}
                        className={ui.buttonSecondary}>Previous</button>
                <p className={ui.muted}>{`Page ${data.page + 1} of ${totalPages}`}</p>
                <button type="button" disabled={data.page + 1 >= totalPages} onClick={() => setPage(data.page + 1)}
                        className={ui.buttonSecondary}>Next</button>
            </div>
        </div>
    );
}
