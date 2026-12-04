"use client";

import { Suspense } from "react";

import Link from "next/link";
import { useParams } from "next/navigation";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import AttemptResultView from "@/components/molecules/AttemptResultView/AttemptResultView";
import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import NextAttemptAction from "@/components/molecules/NextAttemptAction/NextAttemptAction";
import AssessmentPageShell from "@/components/templates/AssessmentPageShell/AssessmentPageShell";
import { useAssessmentResource } from "@/hooks/useAssessmentResource";
import { parseId } from "@/services/assessment-routes";
import { getAssessment, getAttempt, getMyAttempts } from "@/services/assessment-service";
import { useCurrentUser } from "@/services/assessment-session";
import { attemptAvailability } from "@/services/attempt-availability";
import { ui } from "@/styles/assessment-ui";

function AttemptResult({ assessmentId, attemptId }: { assessmentId: number; attemptId: number }) {
    const user = useCurrentUser();
    const { loading, data, error, reload } = useAssessmentResource(
        `${assessmentId}:${attemptId}:${user.userId}:${user.role}`,
        // The quiz (question texts, rules) and my attempts (for "Reattempt") are extras:
        // if either fails, the result itself still shows. Only learners ask for their own attempts;
        // a learner can only open their own results, so these are always "mine".
        () => Promise.all([
            getAttempt(attemptId),
            getAssessment(assessmentId).catch(() => null),
            user.role === "LEARNER" ? getMyAttempts(assessmentId).catch(() => null) : Promise.resolve(null),
        ]));

    if (loading) return <LoadingIndicator label="Loading result..." />;
    if (error || !data) return error ? <ErrorAlert error={error} onRetry={reload} /> : null;
    const [result, quiz, myAttempts] = data;
    return (
        <div className="space-y-6">
            <AttemptResultView result={result} questions={quiz?.questions} />
            {quiz && myAttempts && (
                // "Reattempt" only when a new attempt may start (attempts left, PUBLISHED, not past due).
                <NextAttemptAction assessmentId={assessmentId} startLabel="Reattempt"
                                   availability={attemptAvailability(quiz, myAttempts)} />
            )}
        </div>
    );
}

function AttemptResultContent() {
    const params = useParams<{ assessmentId: string; attemptId: string }>();
    const assessmentId = parseId(params.assessmentId);
    const attemptId = parseId(params.attemptId);

    return (
        <AssessmentPageShell>
            <Link href={assessmentId ? `/assessments/${assessmentId}` : "/assessments"} className={ui.link}>
                Back to quiz
            </Link>
            {assessmentId === null || attemptId === null
                ? <p role="alert" className={ui.fieldError}>Invalid result link.</p>
                : <AttemptResult assessmentId={assessmentId} attemptId={attemptId} />}
        </AssessmentPageShell>
    );
}

/** /assessments/[assessmentId]/results/[attemptId] - one attempt's result. */
export default function AttemptResultPage() {
    // useParams() reads the URL, which Next only knows at request time. The Suspense boundary
    // lets Next stream the page: it sends the fallback first, then the real content.
    return (
        <Suspense fallback={<AssessmentPageShell><LoadingIndicator label="Loading page..." /></AssessmentPageShell>}>
            <AttemptResultContent />
        </Suspense>
    );
}
