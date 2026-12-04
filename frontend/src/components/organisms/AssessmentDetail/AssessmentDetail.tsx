"use client";

import Link from "next/link";
import { useState } from "react";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import StatusBadge from "@/components/atoms/StatusBadge/StatusBadge";
import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import AttemptHistory from "@/components/organisms/AttemptHistory/AttemptHistory";
import LifecycleActions from "@/components/organisms/LifecycleActions/LifecycleActions";
import SettingsForm from "@/components/organisms/SettingsForm/SettingsForm";
import { useAssessmentResource } from "@/hooks/useAssessmentResource";
import { formatDate } from "@/services/assessment-routes";
import {
    changeAssessmentStatus,
    deleteAssessment,
    getAssessment,
    toApiError,
    updateSettings,
} from "@/services/assessment-service";
import { useCurrentUser } from "@/services/assessment-session";
import type { ApiError, LifecycleAction, UpdateSettingsRequest } from "@/types/assessment";

const NOTICES: Record<LifecycleAction, string> = {
    publish: "Quiz published.",
    close: "Quiz closed.",
    reopen: "Quiz reopened.",
    archive: "Quiz archived.",
};

interface AssessmentDetailProps {
    assessmentId: number;
    onDeleted?: () => void;
}

/**
 * Organism: one quiz.
 * Trainer/admin: questions with the correct option marked, lifecycle buttons, settings, links.
 * Learner: the rules (pass mark, time limit, attempts), a Start link if open, and their history.
 * The learner view never contains answers - the API doesn't even send them.
 */
export default function AssessmentDetail({ assessmentId, onDeleted }: AssessmentDetailProps) {
    const user = useCurrentUser();
    const isLearner = user.role === "LEARNER";
    const { loading, data: quiz, error, reload, setData } = useAssessmentResource(
        `${assessmentId}:${user.userId}:${user.role}`, () => getAssessment(assessmentId));
    const [notice, setNotice] = useState<string | null>(null);
    const [actionError, setActionError] = useState<ApiError | null>(null);

    if (loading) return <LoadingIndicator label="Loading quiz..." />;
    if (error || !quiz) return error ? <ErrorAlert error={error} onRetry={reload} /> : null;

    async function handleAction(action: LifecycleAction) {
        setActionError(null);
        setNotice(null);
        try {
            setData(await changeAssessmentStatus(assessmentId, action));
            setNotice(NOTICES[action]);
        } catch (err) {
            setActionError(toApiError(err));
        }
    }

    async function handleSaveSettings(settings: UpdateSettingsRequest) {
        setNotice(null);
        setData(await updateSettings(assessmentId, settings));   // errors are shown by the form
        setNotice("Settings saved.");
    }

    async function handleDelete() {
        setActionError(null);
        try {
            await deleteAssessment(assessmentId);
            onDeleted?.();
        } catch (err) {
            setActionError(toApiError(err));
        }
    }

    return (
        <article className="space-y-4">
            <header className="space-y-1">
                <div className="flex items-center gap-3">
                    <h1 className="text-2xl font-bold">{quiz.title}</h1>
                    {!isLearner && <StatusBadge status={quiz.status} />}
                </div>
                {quiz.description && <p className="text-gray-700">{quiz.description}</p>}
                <ul className="text-sm text-gray-600">
                    <li>Pass mark: {quiz.passingScore}%</li>
                    <li>{quiz.timeLimitMinutes === null ? "No time limit" : `Time limit: ${quiz.timeLimitMinutes} minutes`}</li>
                    <li>Attempts allowed: {quiz.maxAttempts}</li>
                    {quiz.dueAt && <li>Due: {formatDate(quiz.dueAt)}</li>}
                    <li>{quiz.questions.length} question(s), {quiz.totalPoints} point(s)</li>
                </ul>
            </header>

            {notice && <p role="status" className="text-green-700">{notice}</p>}
            {actionError && <ErrorAlert error={actionError} />}

            {isLearner ? (
                <>
                    {quiz.acceptingAttempts ? (
                        <Link href={`/assessments/${quiz.id}/take`}
                              className="inline-block rounded bg-blue-700 px-4 py-2 font-semibold text-white">
                            Start quiz
                        </Link>
                    ) : (
                        <p className="text-gray-600">This quiz is not accepting attempts.</p>
                    )}
                    <AttemptHistory assessmentId={quiz.id} />
                </>
            ) : (
                <>
                    <div className="flex flex-wrap gap-3">
                        {quiz.status === "DRAFT" && (
                            <Link href={`/assessments/${quiz.id}/edit`} className="text-blue-700 underline">Edit questions</Link>
                        )}
                        <Link href={`/assessments/${quiz.id}/attempts`} className="text-blue-700 underline">View attempts</Link>
                    </div>
                    <LifecycleActions assessment={quiz} onAction={handleAction} onDelete={handleDelete} />
                    <SettingsForm key={quiz.id} assessment={quiz} onSave={handleSaveSettings} />
                    <section aria-label="Questions" className="space-y-2">
                        <h2 className="text-lg font-semibold">Questions</h2>
                        <ol className="space-y-2">
                            {quiz.questions.map((question, index) => (
                                <li key={question.id} aria-label={`Question ${index + 1}`}
                                    className="rounded border border-gray-200 bg-white p-3">
                                    <p className="font-medium">{question.prompt} ({question.points} point(s))</p>
                                    <ul className="ml-5 list-disc">
                                        {question.options.map((option) => (
                                            <li key={option.id}>
                                                <span data-correct={option.correct ? "true" : undefined}
                                                      className={option.correct ? "font-semibold text-green-700" : undefined}>
                                                    {option.text}
                                                </span>
                                                {option.correct && <span className="ml-2 text-green-700" title="Right answer">✓</span>}
                                            </li>
                                        ))}
                                    </ul>
                                </li>
                            ))}
                        </ol>
                    </section>
                </>
            )}
        </article>
    );
}
