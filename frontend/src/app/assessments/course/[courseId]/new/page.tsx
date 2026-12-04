"use client";

import { Suspense } from "react";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import QuizBuilderForm from "@/components/organisms/QuizBuilderForm/QuizBuilderForm";
import { parseId } from "@/services/assessment-routes";
import { createAssessment } from "@/services/assessment-service";
import type { CreateAssessmentRequest } from "@/types/assessment";

function NewAssessmentContent() {
    const params = useParams<{ courseId: string }>();
    const router = useRouter();
    const courseId = parseId(params.courseId);

    if (courseId === null) {
        return <main className="p-4"><p role="alert" className="text-red-600">Invalid course link.</p></main>;
    }

    async function handleSubmit(request: CreateAssessmentRequest) {
        const created = await createAssessment(courseId!, request);
        router.push(`/assessments/${created.id}`);
    }

    return (
        <main className="mx-auto max-w-3xl space-y-6 p-4">
            <Link href="/assessments" className="text-blue-700 underline">All quizzes</Link>
            <h1 className="text-2xl font-bold">New quiz</h1>
            <QuizBuilderForm submitLabel="Create quiz" onSubmit={handleSubmit} />
        </main>
    );
}

/** /assessments/course/[courseId]/new - the trainer builds a new DRAFT quiz. */
export default function NewAssessmentPage() {
    // useParams() reads the URL, which Next only knows at request time. The Suspense boundary
    // lets Next stream the page: it sends the fallback first, then the real content.
    return (
        <Suspense fallback={<main className="p-4"><LoadingIndicator label="Loading page..." /></main>}>
            <NewAssessmentContent />
        </Suspense>
    );
}
