"use client";

import { Suspense } from "react";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";

import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import PageHeader from "@/components/molecules/PageHeader/PageHeader";
import QuizBuilderForm from "@/components/organisms/QuizBuilderForm/QuizBuilderForm";
import AssessmentPageShell from "@/components/templates/AssessmentPageShell/AssessmentPageShell";
import { parseId } from "@/services/assessment-routes";
import { createAssessment } from "@/services/assessment-service";
import { ui } from "@/styles/assessment-ui";
import type { CreateAssessmentRequest } from "@/types/assessment";

function NewAssessmentContent() {
    const params = useParams<{ courseId: string }>();
    const router = useRouter();
    const courseId = parseId(params.courseId);

    if (courseId === null) {
        return <AssessmentPageShell><p role="alert" className={ui.fieldError}>Invalid course link.</p></AssessmentPageShell>;
    }

    async function handleSubmit(request: CreateAssessmentRequest) {
        const created = await createAssessment(courseId!, request);
        router.push(`/assessments/${created.id}`);
    }

    return (
        <AssessmentPageShell>
            <Link href="/assessments" className={ui.link}>All quizzes</Link>
            <PageHeader title="New quiz" subtitle="Build a draft quiz - publish it when it's ready." />
            <QuizBuilderForm submitLabel="Create quiz" onSubmit={handleSubmit} />
        </AssessmentPageShell>
    );
}

/** /assessments/course/[courseId]/new - the trainer builds a new DRAFT quiz. */
export default function NewAssessmentPage() {
    // useParams() reads the URL, which Next only knows at request time. The Suspense boundary
    // lets Next stream the page: it sends the fallback first, then the real content.
    return (
        <Suspense fallback={<AssessmentPageShell><LoadingIndicator label="Loading page..." /></AssessmentPageShell>}>
            <NewAssessmentContent />
        </Suspense>
    );
}
