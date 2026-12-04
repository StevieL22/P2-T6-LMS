"use client";

import { Suspense } from "react";

import Link from "next/link";
import { useParams } from "next/navigation";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import PageHeader from "@/components/molecules/PageHeader/PageHeader";
import AttemptsTable from "@/components/organisms/AttemptsTable/AttemptsTable";
import AssessmentPageShell from "@/components/templates/AssessmentPageShell/AssessmentPageShell";
import { parseId } from "@/services/assessment-routes";
import { ui } from "@/styles/assessment-ui";

function AssessmentAttemptsContent() {
    const params = useParams<{ assessmentId: string }>();
    const assessmentId = parseId(params.assessmentId);

    return (
        <AssessmentPageShell width="wide">
            <Link href={assessmentId ? `/assessments/${assessmentId}` : "/assessments"} className={ui.link}>
                Back to quiz
            </Link>
            <PageHeader title="Attempts" subtitle="Every learner's attempts at this quiz, newest first." />
            {assessmentId === null
                ? <p role="alert" className={ui.fieldError}>Invalid quiz link.</p>
                : <AttemptsTable assessmentId={assessmentId} />}
        </AssessmentPageShell>
    );
}

/** /assessments/[assessmentId]/attempts - the course trainer reviews every learner's attempts. */
export default function AssessmentAttemptsPage() {
    // useParams() reads the URL, which Next only knows at request time. The Suspense boundary
    // lets Next stream the page: it sends the fallback first, then the real content.
    return (
        <Suspense fallback={<AssessmentPageShell><LoadingIndicator label="Loading page..." /></AssessmentPageShell>}>
            <AssessmentAttemptsContent />
        </Suspense>
    );
}
