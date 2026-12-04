import PassFailBadge from "@/components/atoms/PassFailBadge/PassFailBadge";
import type { AttemptResult, QuestionView } from "@/types/assessment";

interface AttemptResultViewProps {
    result: AttemptResult;
    /** The quiz's questions (without answers), to show prompts and the learner's chosen option. */
    questions?: QuestionView[];
}

/**
 * Molecule: one attempt's result. For each question it shows the learner's OWN answer and whether it was
 * right - never which option was correct, so results can't be passed around as an answer key.
 */
export default function AttemptResultView({ result, questions = [] }: AttemptResultViewProps) {
    const items = questions.length > 0
        ? questions.map((question) => ({ id: question.id, question,
            answer: result.answers.find((a) => a.questionId === question.id) }))
        : result.answers.map((answer) => ({ id: answer.questionId, question: undefined, answer }));

    return (
        <section aria-label="Result" className="space-y-3 rounded-lg border border-gray-200 bg-white p-4">
            <h2 className="text-xl font-semibold">Attempt {result.attemptNumber}</h2>
            {result.status === "EXPIRED" && (
                <p className="text-amber-700">The time limit ran out before this attempt was submitted.</p>
            )}
            <div className="flex flex-wrap items-center gap-4">
                <p className="text-3xl font-bold">{result.score === null ? "-" : `${result.score}%`}</p>
                {result.earnedPoints !== null && <p>{result.earnedPoints} / {result.totalPoints} points</p>}
                <p>Pass mark: {result.passingScore}%</p>
                <PassFailBadge passed={result.passed} />
            </div>
            {items.length > 0 && (
                <ol className="space-y-2">
                    {items.map(({ id, question, answer }, index) => {
                        const chosen = question?.options.find((o) => o.id === answer?.selectedOptionId);
                        return (
                            <li key={id} aria-label={`Question ${index + 1}`} className="rounded border border-gray-100 p-2">
                                {question && <p className="font-medium">{question.prompt}</p>}
                                {answer ? (
                                    <p>
                                        {chosen && <>Your answer: {chosen.text} - </>}
                                        <span className={answer.correct ? "text-green-700" : "text-red-700"}>
                                            {answer.correct ? "Correct" : "Incorrect"}
                                        </span>
                                    </p>
                                ) : (
                                    <p className="text-gray-500">Not answered</p>
                                )}
                            </li>
                        );
                    })}
                </ol>
            )}
        </section>
    );
}
