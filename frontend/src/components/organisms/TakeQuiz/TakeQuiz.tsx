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
import { ui } from "@/styles/assessment-ui";
import type { ApiError, AttemptResult, AttemptStart } from "@/types/assessment";

function BackLink({ assessmentId }: { assessmentId: number }) {
    return <Link href={`/assessments/${assessmentId}`} className={ui.link}>Back to quiz</Link>;
}

/**
 * Organism (learner): start or resume an attempt, answer, submit, see the result.
 * The countdown shows the SERVER's deadline and submits automatically at zero; if the browser was
 * asleep and the server says it's too late, the server wins and its message is shown.
 *
 * Every visit asks the server again (POST .../attempts): it returns the attempt IN_PROGRESS (resumed)
 * or starts a new one. The answers and the result live in <AttemptForm key={attemptId}>, so another
 * attempt always starts clean - Next 16 keeps a left page's state, which once showed an old result.
 */
export default function TakeQuiz({ assessmentId }: { assessmentId: number }) {
    const user = useCurrentUser();
    const { loading, data: attempt, error } = useAssessmentResource(
        `${assessmentId}:${user.userId}`, () => startAttempt(assessmentId));

    if (loading) return <LoadingIndicator label="Starting your attempt..." />;
    if (error || !attempt) {
        return <div className="space-y-3">{error && <ErrorAlert error={error} />}<BackLink assessmentId={assessmentId} /></div>;
    }
    return <AttemptForm key={attempt.attemptId} assessmentId={assessmentId} attempt={attempt} />;
}

/** One attempt: questions, countdown, submit, then its result. */
function AttemptForm({ assessmentId, attempt }: { assessmentId: number; attempt: AttemptStart }) {
    const [answers, setAnswers] = useState<Record<number, number>>({});
    const answersRef = useRef<Record<number, number>>({});
    const submittingRef = useRef(false);
    const [submitting, setSubmitting] = useState(false);
    const [result, setResult] = useState<AttemptResult | null>(null);
    const [submitError, setSubmitError] = useState<ApiError | null>(null);

    const backLink = <BackLink assessmentId={assessmentId} />;

    const questions = attempt.assessment.questions;

    function choose(questionId: number, optionId: number) {
        answersRef.current = { ...answersRef.current, [questionId]: optionId };
        setAnswers(answersRef.current);
    }

    async function submit() {
        if (submittingRef.current) return;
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
                <h1 className={ui.title}>{attempt.assessment.title}</h1>
                <AttemptResultView result={result} questions={questions} />
                {backLink}
            </div>
        );
    }

    const answered = questions.filter((q) => answers[q.id] !== undefined).length;

    return (
        <div className="space-y-4">
            <header className="sticky top-0 z-10 -mx-2 flex flex-wrap items-center justify-between gap-2 bg-[#f4f6fb]/95 px-2 py-2 backdrop-blur">
                <div>
                    <h1 className={ui.title}>{attempt.assessment.title}</h1>
                    <p className={ui.subtitle}>{`Attempt ${attempt.attemptNumber} of ${attempt.maxAttempts}`}</p>
                </div>
                <CountdownTimer deadlineAt={attempt.deadlineAt} onExpire={submit} />
            </header>
            {attempt.resumed && <p className={ui.notice}>Resuming your attempt in progress.</p>}

            {questions.map((question, index) => (
                <div key={question.id} role="radiogroup"
                     aria-label={`${index + 1}. ${question.prompt} (${question.points} point${question.points === 1 ? "" : "s"})`}
                     className={`space-y-3 ${ui.card}`}>
                    <p className="font-medium text-[#172554]">{index + 1}. {question.prompt}</p>
                    {question.options.map((option) => (
                        <label key={option.id} className="flex cursor-pointer items-center gap-3 rounded-[7px] border border-[#dfe4ed] px-3 py-2 text-[#334155] hover:bg-[#f8fafc] has-[:checked]:border-[#243b73] has-[:checked]:bg-[#f0f2f7]">
                            <input type="radio" name={`question-${question.id}`} checked={answers[question.id] === option.id}
                                   onChange={() => choose(question.id, option.id)} />
                            {option.text}
                        </label>
                    ))}
                </div>
            ))}

            <p className={ui.muted}>{`${answered} of ${questions.length} answered`}</p>
            {submitError && <ErrorAlert error={submitError} />}
            <div className="flex items-center gap-4">
                <button type="button" onClick={submit} disabled={submitting}
                        className={ui.buttonPrimary}>
                    Submit answers
                </button>
                {backLink}
            </div>
        </div>
    );
}
