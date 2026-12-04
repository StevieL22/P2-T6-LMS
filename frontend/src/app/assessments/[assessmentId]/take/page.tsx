"use client";

import { Suspense } from "react";

import { useParams } from "next/navigation";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import TakeQuiz from "@/components/organisms/TakeQuiz/TakeQuiz";
import { parseId } from "@/services/assessment-routes";

function TakeAssessmentContent() {
    const params = useParams<{ assessmentId: string }>();
    const assessmentId = parseId(params.assessmentId);

    return (
        <main className="mx-auto max-w-3xl space-y-6 p-4">
            {assessmentId === null
                ? <p role="alert" className="text-red-600">Invalid quiz link.</p>
                : <TakeQuiz assessmentId={assessmentId} />}
        </main>
    );
}

/** /assessments/[assessmentId]/take - the learner takes the quiz. */
export default function TakeAssessmentPage() {
    // useParams() reads the URL, which Next only knows at request time. The Suspense boundary
    // lets Next stream the page: it sends the fallback first, then the real content.
    return (
        <Suspense fallback={<main className="p-4"><LoadingIndicator label="Loading page..." /></main>}>
            <TakeAssessmentContent />
        </Suspense>
    );
}
