"use client";

import { Suspense } from "react";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import AssessmentDetail from "@/components/organisms/AssessmentDetail/AssessmentDetail";
import { parseId } from "@/services/assessment-routes";

function AssessmentDetailContent() {
    const params = useParams<{ assessmentId: string }>();
    const router = useRouter();
    const assessmentId = parseId(params.assessmentId);

    return (
        <main className="mx-auto max-w-3xl space-y-6 p-4">
            <Link href="/assessments" className="text-blue-700 underline">All quizzes</Link>
            {assessmentId === null
                ? <p role="alert" className="text-red-600">Invalid quiz link.</p>
                : <AssessmentDetail assessmentId={assessmentId} onDeleted={() => router.push("/assessments")} />}
        </main>
    );
}

/** /assessments/[assessmentId] - one quiz (trainer: manage it; learner: start it, see history). */
export default function AssessmentDetailPage() {
    // useParams() reads the URL, which Next only knows at request time. The Suspense boundary
    // lets Next stream the page: it sends the fallback first, then the real content.
    return (
        <Suspense fallback={<main className="p-4"><LoadingIndicator label="Loading page..." /></main>}>
            <AssessmentDetailContent />
        </Suspense>
    );
}
