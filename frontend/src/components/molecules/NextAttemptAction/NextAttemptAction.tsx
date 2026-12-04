import Link from "next/link";

import type { AttemptAvailability } from "@/services/attempt-availability";
import { ui } from "@/styles/assessment-ui";

interface NextAttemptActionProps {
    assessmentId: number;
    availability: AttemptAvailability;
    /** "Start quiz" on the quiz page, "Reattempt" on the results page. */
    startLabel: string;
}

/**
 * Molecule (learner): "X of Y attempts used" plus the ONE thing the learner can do next -
 * start / resume (both go to the take page) or the reason they can't.
 */
export default function NextAttemptAction({ assessmentId, availability, startLabel }: NextAttemptActionProps) {
    const { action, usedText } = availability;
    const takeHref = `/assessments/${assessmentId}/take`;

    return (
        <div className="flex flex-wrap items-center gap-4">
            {action.kind === "start" && <Link href={takeHref} className={ui.buttonPrimary}>{startLabel}</Link>}
            {action.kind === "resume" && <Link href={takeHref} className={ui.buttonPrimary}>Resume quiz</Link>}
            {action.kind === "blocked" && <p className="font-semibold text-[#334155]">{action.message}</p>}
            <p className={ui.muted}>{usedText}</p>
        </div>
    );
}
