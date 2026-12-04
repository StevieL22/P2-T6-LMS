"use client";

import Link from "next/link";
import { useRef, useState } from "react";

import CountdownTimer from "@/components/atoms/CountdownTimer/CountdownTimer";
import LoadingIndicator from "@/components/atoms/LoadingIndicator/LoadingIndicator";
import AttemptResultView from "@/components/molecules/AttemptResultView/AttemptResultView";
import ErrorAlert from "@/components/molecules/ErrorAlert/ErrorAlert";
import { useAssessmentResource } from "@/hooks/useAssessmentResource";
import { startAttempt, submitAttempt, toApiError } from "@/services/assessment-service";
import { useCurrentUser } from "@/services/assessment-session";
import type { ApiError, AttemptResult } from "@/types/assessment";

/**
 * Organism (learner): start or resume an attempt, answer, submit, see the result.
 * The countdown shows the SERVER's deadline and submits automatically at zero; if the browser was
 * asleep and the server says it's too late, the server wins and its message is shown.
 */
export default function TakeQuiz({ assessmentId }: { assessmentId: number }) {
    const user = useCurrentUser();
    const { loading, data: attempt, error } = useAssessmentResource(
        `${assessmentId}:${user.userId}`, () => startAttempt(assessmentId));
    const [answers, setAnswers] = useState<Record<number, number>>({});
    const answersRef = useRef<Record<number, number>>({});
    const submittingRef = useRef(false);
    const [submitting, setSubmitting] = useState(false);
    const [result, setResult] = useState<AttemptResult | null>(null);
    const [submitError, setSubmitError] = useState<ApiError | null>(null);

    const backLink = (
        <Link href={`/assessments/${assessmentId}`} className="text-blue-700 underline">Back to quiz</Link>
    );

    if (loading) return <LoadingIndicator label="Starting your attempt..." />;
    if (error || !attempt) return <div className="space-y-3">{error && <ErrorAlert error={error} />}{backLink}</div>;

    const questions = attempt.assessment.questions;

    function choose(questionId: number, optionId: number) {
        answersRef.current = { ...answersRef.current, [questionId]: optionId };
        setAnswers(answersRef.current);
    }

    async function submit() {
        if (!attempt || submittingRef.current) return;
        submittingRef.current = true;
        setSubmitting(true);
        setSubmitError(null);
        try {
            const body = Object.entries(answersRef.current)
                .map(([questionId, optionId]) => ({ questionId: Number(questionId), selectedOptionId: optionId }));
            setResult(await submitAttempt(attempt.attemptId, { answers: body }));
        } catch (err) {
            setSubmitError(toApiError(err));
        } finally {
            submittingRef.current = false;
            setSubmitting(false);
        }
    }

    if (result) {
        return (
            <div className="space-y-3">
                <h1 className="text-2xl font-bold">{attempt.assessment.title}</h1>
                <AttemptResultView result={result} questions={questions} />
                {backLink}
            </div>
        );
    }

    const answered = questions.filter((q) => answers[q.id] !== undefined).length;

    return (
        <div className="space-y-4">
            <header className="flex flex-wrap items-center justify-between gap-2">
                <div>
                    <h1 className="text-2xl font-bold">{attempt.assessment.title}</h1>
                    <p className="text-gray-600">{`Attempt ${attempt.attemptNumber} of ${attempt.maxAttempts}`}</p>
                </div>
                <CountdownTimer deadlineAt={attempt.deadlineAt} onExpire={submit} />
            </header>
            {attempt.resumed && <p className="text-amber-700">Resuming your attempt in progress.</p>}

            {questions.map((question, index) => (
                <div key={question.id} role="radiogroup"
                     aria-label={`${index + 1}. ${question.prompt} (${question.points} point${question.points === 1 ? "" : "s"})`}
                     className="space-y-2 rounded-lg border border-gray-200 bg-white p-4">
                    <p className="font-medium">{index + 1}. {question.prompt}</p>
                    {question.options.map((option) => (
                        <label key={option.id} className="flex items-center gap-2">
                            <input type="radio" name={`question-${question.id}`} checked={answers[question.id] === option.id}
                                   onChange={() => choose(question.id, option.id)} />
                            {option.text}
                        </label>
                    ))}
                </div>
            ))}

            <p className="text-sm text-gray-600">{`${answered} of ${questions.length} answered`}</p>
            {submitError && <ErrorAlert error={submitError} />}
            <div className="flex items-center gap-4">
                <button type="button" onClick={submit} disabled={submitting}
                        className="rounded bg-blue-700 px-4 py-2 font-semibold text-white disabled:opacity-60">
                    Submit answers
                </button>
                {backLink}
            </div>
        </div>
    );
}
