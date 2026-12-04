"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";

import QuizBuilderForm from "@/components/organisms/QuizBuilderForm/QuizBuilderForm";
import { parseId } from "@/services/assessment-routes";
import { createAssessment } from "@/services/assessment-service";
import type { CreateAssessmentRequest } from "@/types/assessment";

/** /assessments/course/[courseId]/new - the trainer builds a new DRAFT quiz. */
export default function NewAssessmentPage() {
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
