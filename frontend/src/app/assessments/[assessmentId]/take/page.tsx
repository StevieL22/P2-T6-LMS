"use client";

import { useParams } from "next/navigation";

import TakeQuiz from "@/components/organisms/TakeQuiz/TakeQuiz";
import { parseId } from "@/services/assessment-routes";

/** /assessments/[assessmentId]/take - the learner takes the quiz. */
export default function TakeAssessmentPage() {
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
