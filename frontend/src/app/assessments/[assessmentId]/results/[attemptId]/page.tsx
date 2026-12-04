"use client";

import { Suspense } from "react";

import Link from "next/link";
import { useParams } from "next/navigation";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import AttemptResultView from "@/components/molecules/AttemptResultView/AttemptResultView";
import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import { useAssessmentResource } from "@/hooks/useAssessmentResource";
import { parseId } from "@/services/assessment-routes";
import { getAssessment, getAttempt } from "@/services/assessment-service";
import { useCurrentUser } from "@/services/assessment-session";

function AttemptResult({ assessmentId, attemptId }: { assessmentId: number; attemptId: number }) {
    const user = useCurrentUser();
    const { loading, data, error, reload } = useAssessmentResource(
        `${assessmentId}:${attemptId}:${user.userId}:${user.role}`,
        // The quiz is only needed for the question texts; the result still shows without it.
        () => Promise.all([getAttempt(attemptId), getAssessment(assessmentId).catch(() => null)]));

    if (loading) return <LoadingIndicator label="Loading result..." />;
    if (error || !data) return error ? <ErrorAlert error={error} onRetry={reload} /> : null;
    const [result, quiz] = data;
    return <AttemptResultView result={result} questions={quiz?.questions} />;
}

function AttemptResultContent() {
    const params = useParams<{ assessmentId: string; attemptId: string }>();
    const assessmentId = parseId(params.assessmentId);
    const attemptId = parseId(params.attemptId);

    return (
        <main className="mx-auto max-w-3xl space-y-6 p-4">
            <Link href={assessmentId ? `/assessments/${assessmentId}` : "/assessments"} className="text-blue-700 underline">
                Back to quiz
            </Link>
            {assessmentId === null || attemptId === null
                ? <p role="alert" className="text-red-600">Invalid result link.</p>
                : <AttemptResult assessmentId={assessmentId} attemptId={attemptId} />}
        </main>
    );
}

/** /assessments/[assessmentId]/results/[attemptId] - one attempt's result. */
export default function AttemptResultPage() {
    // useParams() reads the URL, which Next only knows at request time. The Suspense boundary
    // lets Next stream the page: it sends the fallback first, then the real content.
    return (
        <Suspense fallback={<main className="p-4"><LoadingIndicator label="Loading page..." /></main>}>
            <AttemptResultContent />
        </Suspense>
    );
}
