"use client";

import { Suspense } from "react";

import { useParams } from "next/navigation";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import TakeQuiz from "@/components/organisms/TakeQuiz/TakeQuiz";
import AssessmentPageShell from "@/components/templates/AssessmentPageShell/AssessmentPageShell";
import { parseId } from "@/services/assessment-routes";
import { ui } from "@/styles/assessment-ui";

function TakeAssessmentContent() {
    const params = useParams<{ assessmentId: string }>();
    const assessmentId = parseId(params.assessmentId);

    return (
        <AssessmentPageShell>
            {assessmentId === null
                ? <p role="alert" className={ui.fieldError}>Invalid quiz link.</p>
                : <TakeQuiz assessmentId={assessmentId} />}
        </AssessmentPageShell>
    );
}

/** /assessments/[assessmentId]/take - the learner takes the quiz. */
export default function TakeAssessmentPage() {
    // useParams() reads the URL, which Next only knows at request time. The Suspense boundary
    // lets Next stream the page: it sends the fallback first, then the real content.
    return (
        <Suspense fallback={<AssessmentPageShell><LoadingIndicator label="Loading page..." /></AssessmentPageShell>}>
            <TakeAssessmentContent />
        </Suspense>
    );
}
