"use client";

import { Suspense } from "react";

import Link from "next/link";
import { useParams } from "next/navigation";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import AttemptsTable from "@/components/organisms/AttemptsTable/AttemptsTable";
import { parseId } from "@/services/assessment-routes";

function AssessmentAttemptsContent() {
    const params = useParams<{ assessmentId: string }>();
    const assessmentId = parseId(params.assessmentId);

    return (
        <main className="mx-auto max-w-4xl space-y-6 p-4">
            <Link href={assessmentId ? `/assessments/${assessmentId}` : "/assessments"} className="text-blue-700 underline">
                Back to quiz
            </Link>
            <h1 className="text-2xl font-bold">Attempts</h1>
            {assessmentId === null
                ? <p role="alert" className="text-red-600">Invalid quiz link.</p>
                : <AttemptsTable assessmentId={assessmentId} />}
        </main>
    );
}

/** /assessments/[assessmentId]/attempts - the course trainer reviews every learner's attempts. */
export default function AssessmentAttemptsPage() {
    // useParams() reads the URL, which Next only knows at request time. The Suspense boundary
    // lets Next stream the page: it sends the fallback first, then the real content.
    return (
        <Suspense fallback={<main className="p-4"><LoadingIndicator label="Loading page..." /></main>}>
            <AssessmentAttemptsContent />
        </Suspense>
    );
}
