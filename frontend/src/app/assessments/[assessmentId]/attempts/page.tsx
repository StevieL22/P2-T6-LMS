"use client";

import Link from "next/link";
import { useParams } from "next/navigation";

import AttemptsTable from "@/components/organisms/AttemptsTable/AttemptsTable";
import { parseId } from "@/services/assessment-routes";

/** /assessments/[assessmentId]/attempts - the course trainer reviews every learner's attempts. */
export default function AssessmentAttemptsPage() {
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
