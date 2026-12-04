"use client";

import { Suspense } from "react";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import PageHeader from "@/components/molecules/PageHeader/PageHeader";
import QuizBuilderForm from "@/components/organisms/QuizBuilderForm/QuizBuilderForm";
import AssessmentPageShell from "@/components/templates/AssessmentPageShell/AssessmentPageShell";
import { useAssessmentResource } from "@/hooks/useAssessmentResource";
import { parseId } from "@/services/assessment-routes";
import { getAssessment, updateDraft } from "@/services/assessment-service";
import { useCurrentUser } from "@/services/assessment-session";
import { ui } from "@/styles/assessment-ui";
import type { CreateAssessmentRequest } from "@/types/assessment";

function EditDraft({ assessmentId }: { assessmentId: number }) {
    const router = useRouter();
    const user = useCurrentUser();
    const { loading, data, error, reload } = useAssessmentResource(
        `${assessmentId}:${user.userId}:${user.role}`, () => getAssessment(assessmentId));

    if (loading) return <LoadingIndicator label="Loading quiz..." />;
    if (error || !data) return error ? <ErrorAlert error={error} onRetry={reload} /> : null;
    if (data.status !== "DRAFT") {
        return <p className={ui.notice}>Only draft quizzes can be edited.</p>;
    }

    async function handleSubmit(request: CreateAssessmentRequest) {
        await updateDraft(assessmentId, request);
        router.push(`/assessments/${assessmentId}`);
    }

    return <QuizBuilderForm initial={data} submitLabel="Save changes" onSubmit={handleSubmit} />;
}

function EditAssessmentContent() {
    const params = useParams<{ assessmentId: string }>();
    const assessmentId = parseId(params.assessmentId);

    return (
        <AssessmentPageShell>
            <Link href={assessmentId ? `/assessments/${assessmentId}` : "/assessments"} className={ui.link}>
                Back to quiz
            </Link>
            <PageHeader title="Edit quiz" subtitle="Change a draft quiz's details and questions." />
            {assessmentId === null
                ? <p role="alert" className={ui.fieldError}>Invalid quiz link.</p>
                : <EditDraft assessmentId={assessmentId} />}
        </AssessmentPageShell>
    );
}

/** /assessments/[assessmentId]/edit - replace a DRAFT's details and questions. */
export default function EditAssessmentPage() {
    // useParams() reads the URL, which Next only knows at request time. The Suspense boundary
    // lets Next stream the page: it sends the fallback first, then the real content.
    return (
        <Suspense fallback={<AssessmentPageShell><LoadingIndicator label="Loading page..." /></AssessmentPageShell>}>
            <EditAssessmentContent />
        </Suspense>
    );
}
