import Link from "next/link";

import type { AttemptAvailability } from "@/services/attempt-availability";

interface NextAttemptActionProps {
    assessmentId: number;
    availability: AttemptAvailability;
    /** "Start quiz" on the quiz page, "Reattempt" on the results page. */
    startLabel: string;
}

const BUTTON = "inline-block rounded bg-blue-700 px-4 py-2 font-semibold text-white";

/**
 * Molecule (learner): "X of Y attempts used" plus the ONE thing the learner can do next -
 * start / resume (both go to the take page) or the reason they can't.
 */
export default function NextAttemptAction({ assessmentId, availability, startLabel }: NextAttemptActionProps) {
    const { action, usedText } = availability;
    const takeHref = `/assessments/${assessmentId}/take`;

    return (
        <div className="flex flex-wrap items-center gap-4">
            {action.kind === "start" && <Link href={takeHref} className={BUTTON}>{startLabel}</Link>}
            {action.kind === "resume" && <Link href={takeHref} className={BUTTON}>Resume quiz</Link>}
            {action.kind === "blocked" && <p className="font-medium text-gray-700">{action.message}</p>}
            <p className="text-sm text-gray-600">{usedText}</p>
        </div>
    );
}
