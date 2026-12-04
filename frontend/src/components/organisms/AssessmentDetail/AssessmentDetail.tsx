"use client";

import Link from "next/link";
import { useState } from "react";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import StatusBadge from "@/components/atoms/StatusBadge/StatusBadge";
import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import NextAttemptAction from "@/components/molecules/NextAttemptAction/NextAttemptAction";
import PageHeader from "@/components/molecules/PageHeader/PageHeader";
import { AttemptHistoryTable } from "@/components/organisms/AttemptHistory/AttemptHistory";
import LifecycleActions from "@/components/organisms/LifecycleActions/LifecycleActions";
import SettingsForm from "@/components/organisms/SettingsForm/SettingsForm";
import { useAssessmentResource } from "@/hooks/useAssessmentResource";
import { formatDate } from "@/services/assessment-routes";
import {
    changeAssessmentStatus,
    deleteAssessment,
    getAssessment,
    getMyAttempts,
    toApiError,
    updateSettings,
} from "@/services/assessment-service";
import { useCurrentUser } from "@/services/assessment-session";
import { attemptAvailability } from "@/services/attempt-availability";
import { ui } from "@/styles/assessment-ui";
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
 * Learner: the rules (pass mark, time limit, attempts), "X of Y attempts used", ONE next step
 * (Start quiz / Resume quiz / why not - see attemptAvailability) and their history.
 * The learner view never contains answers - the API doesn't even send them.
 */
export default function AssessmentDetail({ assessmentId, onDeleted }: AssessmentDetailProps) {
    const user = useCurrentUser();
    const isLearner = user.role === "LEARNER";
    const { loading, data: quiz, error, reload, setData } = useAssessmentResource(
        `${assessmentId}:${user.userId}:${user.role}`, () => getAssessment(assessmentId));
    // Learners also need their own attempts (count, open attempt). Loaded once, used by the
    // next-step button AND the history table. Trainers don't call it (the API would say 403).
    const myAttempts = useAssessmentResource(
        `${assessmentId}:${user.userId}:${user.role}:mine`,
        () => (isLearner ? getMyAttempts(assessmentId) : Promise.resolve(null)));
    const [notice, setNotice] = useState<string | null>(null);
    const [actionError, setActionError] = useState<ApiError | null>(null);

    if (loading || (isLearner && myAttempts.loading)) return <LoadingIndicator label="Loading quiz..." />;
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
        <article className="space-y-6">
            <PageHeader title={quiz.title} subtitle={quiz.description}
                        badge={!isLearner && <StatusBadge status={quiz.status} />} />
            <section aria-label="Quiz rules" className={ui.card}>
                <ul className="grid gap-x-6 gap-y-2 text-sm text-[#334155] sm:grid-cols-3">
                    <li>Pass mark: {quiz.passingScore}%</li>
                    <li>{quiz.timeLimitMinutes === null ? "No time limit" : `Time limit: ${quiz.timeLimitMinutes} minutes`}</li>
                    <li>Attempts allowed: {quiz.maxAttempts}</li>
                    {quiz.dueAt && <li>Due: {formatDate(quiz.dueAt)}</li>}
                    <li>{quiz.questions.length} question(s), {quiz.totalPoints} point(s)</li>
                </ul>
            </section>

            {notice && <p role="status" className={ui.success}>{notice}</p>}
            {actionError && <ErrorAlert error={actionError} />}

            {isLearner ? (
                <>
                    {myAttempts.error && <ErrorAlert error={myAttempts.error} onRetry={myAttempts.reload} />}
                    {myAttempts.data && (
                        <>
                            <div className={ui.card}>
                                <NextAttemptAction assessmentId={quiz.id} startLabel="Start quiz"
                                                   availability={attemptAvailability(quiz, myAttempts.data)} />
                            </div>
                            <section aria-label="My attempts" className="space-y-3">
                                <h2 className={ui.sectionTitle}>My attempts</h2>
                                <AttemptHistoryTable assessmentId={quiz.id} attempts={myAttempts.data} />
                            </section>
                        </>
                    )}
                </>
            ) : (
                <>
                    <div className={`flex flex-wrap items-center justify-between gap-3 ${ui.card}`}>
                        <LifecycleActions assessment={quiz} onAction={handleAction} onDelete={handleDelete} />
                        <div className="flex flex-wrap gap-4">
                            {quiz.status === "DRAFT" && (
                                <Link href={`/assessments/${quiz.id}/edit`} className={ui.link}>Edit questions</Link>
                            )}
                            <Link href={`/assessments/${quiz.id}/attempts`} className={ui.link}>View attempts</Link>
                        </div>
                    </div>
                    <SettingsForm key={quiz.id} assessment={quiz} onSave={handleSaveSettings} />
                    <section aria-label="Questions" className="space-y-3">
                        <h2 className={ui.sectionTitle}>Questions</h2>
                        <ol className="space-y-3">
                            {quiz.questions.map((question, index) => (
                                <li key={question.id} aria-label={`Question ${index + 1}`}
                                    className={ui.card}>
                                    <p className="font-medium text-[#172554]">{question.prompt} ({question.points} point(s))</p>
                                    <ul className="ml-5 mt-2 list-disc space-y-1 text-sm text-[#334155]">
                                        {question.options.map((option) => (
                                            <li key={option.id}>
                                                <span data-correct={option.correct ? "true" : undefined}
                                                      className={option.correct ? "font-semibold text-[#166534]" : undefined}>
                                                    {option.text}
                                                </span>
                                                {option.correct && <span className="ml-2 text-[#166534]" title="Right answer">✓</span>}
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
