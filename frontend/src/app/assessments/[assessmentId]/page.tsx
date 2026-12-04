"use client";

import { Suspense } from "react";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import AssessmentDetail from "@/components/organisms/AssessmentDetail/AssessmentDetail";
import AssessmentPageShell from "@/components/templates/AssessmentPageShell/AssessmentPageShell";
import { parseId } from "@/services/assessment-routes";
import { ui } from "@/styles/assessment-ui";

function AssessmentDetailContent() {
    const params = useParams<{ assessmentId: string }>();
    const router = useRouter();
    const assessmentId = parseId(params.assessmentId);

    return (
        <AssessmentPageShell>
            <Link href="/assessments" className={ui.link}>All quizzes</Link>
            {assessmentId === null
                ? <p role="alert" className={ui.fieldError}>Invalid quiz link.</p>
                : <AssessmentDetail assessmentId={assessmentId} onDeleted={() => router.push("/assessments")} />}
        </AssessmentPageShell>
    );
}

/** /assessments/[assessmentId] - one quiz (trainer: manage it; learner: start it, see history). */
export default function AssessmentDetailPage() {
    // useParams() reads the URL, which Next only knows at request time. The Suspense boundary
    // lets Next stream the page: it sends the fallback first, then the real content.
    return (
        <Suspense fallback={<AssessmentPageShell><LoadingIndicator label="Loading page..." /></AssessmentPageShell>}>
            <AssessmentDetailContent />
        </Suspense>
    );
}
