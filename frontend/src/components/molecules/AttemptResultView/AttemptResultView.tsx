import PassFailBadge from "@/components/atoms/PassFailBadge/PassFailBadge";
import { ui } from "@/styles/assessment-ui";
import type { AttemptResult, QuestionView } from "@/types/assessment";

interface AttemptResultViewProps {
    result: AttemptResult;
    /** The quiz's questions (without answers), to show prompts and the learner's chosen option. */
    questions?: QuestionView[];
}

/**
 * Molecule: one attempt's result. For each question it shows the learner's OWN answer and whether it was
 * right - never which option was correct, so results can't be passed around as an answer key.
 * CODING answers show the learner's own code and how many tests passed (never the hidden tests).
 */
export default function AttemptResultView({ result, questions = [] }: AttemptResultViewProps) {
    const items = questions.length > 0
        ? questions.map((question) => ({ id: question.id, question,
            answer: result.answers.find((a) => a.questionId === question.id) }))
        : result.answers.map((answer) => ({ id: answer.questionId, question: undefined, answer }));

    return (
        <section aria-label="Result" className={`space-y-4 ${ui.card}`}>
            <h2 className={ui.sectionTitle}>Attempt {result.attemptNumber}</h2>
            {result.status === "EXPIRED" && (
                <p className={ui.notice}>The time limit ran out before this attempt was submitted.</p>
            )}
            <div className="flex flex-wrap items-center gap-4">
                <p className="text-[30px] font-bold leading-none text-[#172554]">{result.score === null ? "-" : `${result.score}%`}</p>
                {result.earnedPoints !== null && <p className={ui.muted}>{result.earnedPoints} / {result.totalPoints} points</p>}
                <p className={ui.muted}>Pass mark: {result.passingScore}%</p>
                <PassFailBadge passed={result.passed} />
            </div>
            {items.length > 0 && (
                <ol className="space-y-2">
                    {items.map(({ id, question, answer }, index) => {
                        const chosen = question?.options.find((o) => o.id === answer?.selectedOptionId);
                        return (
                            <li key={id} aria-label={`Question ${index + 1}`} className="rounded-lg border border-[#e2e8f0] p-3">
                                {question && <p className="font-medium text-[#20283a]">{question.prompt}</p>}
                                {answer ? (
                                    <>
                                        <p className="text-sm text-[#334155]">
                                            {chosen && <>Your answer: {chosen.text} - </>}
                                            <span className={answer.correct ? "font-semibold text-[#166534]" : "font-semibold text-[#991b1b]"}>
                                                {answer.correct ? "Correct" : "Incorrect"}
                                            </span>
                                        </p>
                                        {answer.testsTotal !== undefined && (
                                            // CODING: counts only - hidden tests' inputs/outputs are never shown
                                            <p className={ui.muted}>{`Tests passed: ${answer.testsPassed} of ${answer.testsTotal}`}</p>
                                        )}
                                        {answer.code !== undefined && (
                                            <details className="text-sm">
                                                <summary className="cursor-pointer text-[#243b73]">Your code</summary>
                                                <pre className="mt-1 overflow-x-auto rounded-md bg-[#f8fafc] p-2 font-mono">{answer.code}</pre>
                                            </details>
                                        )}
                                    </>
                                ) : (
                                    <p className={ui.muted}>Not answered</p>
                                )}
                            </li>
                        );
                    })}
                </ol>
            )}
        </section>
    );
}
