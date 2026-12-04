import { SUBMIT_GRACE_MS } from "@/types/assessment";
import type { Assessment, AttemptResult } from "@/types/assessment";

export type BlockReason = "NO_ATTEMPTS_LEFT" | "CLOSED" | "PAST_DUE" | "NOT_OPEN";

export type NextAttemptAction =
    | { kind: "start" }
    | { kind: "resume"; attemptId: number }
    | { kind: "blocked"; reason: BlockReason; message: string };

export interface AttemptAvailability {
    used: number;
    max: number;
    remaining: number;
    /** e.g. "2 of 3 attempts used" */
    usedText: string;
    action: NextAttemptAction;
}

const MESSAGES: Record<BlockReason, string> = {
    NO_ATTEMPTS_LEFT: "No attempts left",
    CLOSED: "This quiz is closed.",
    PAST_DUE: "The due date has passed.",
    NOT_OPEN: "This quiz is not accepting attempts.",
};

const blocked = (reason: BlockReason): NextAttemptAction => ({ kind: "blocked", reason, message: MESSAGES[reason] });

/**
 * Can this IN_PROGRESS attempt still be resumed? The server accepts it until deadline + grace
 * (AttemptService.SUBMIT_GRACE); after that, the next start marks it EXPIRED.
 */
export function canResume(attempt: AttemptResult, now: number = Date.now()): boolean {
    return attempt.status === "IN_PROGRESS" && hasTimeLeft(attempt, now);
}

function hasTimeLeft(attempt: AttemptResult, now: number): boolean {
    return attempt.deadlineAt === null || now <= Date.parse(attempt.deadlineAt) + SUBMIT_GRACE_MS;
}

/**
 * What may the learner do next on this quiz? Checks in the SAME order as the backend's
 * AttemptService.start(), so the page never offers a button the server would refuse:
 *   1. an open attempt with time left -> resume it (even if the quiz was closed meanwhile)
 *   2. quiz not accepting new attempts -> closed / due date passed / not open
 *   3. every attempt used -> no attempts left
 *   4. otherwise -> start a new one
 * Every attempt counts as used (submitted, expired, or in progress), like on the server.
 * The server still has the final say; this only decides what the page shows.
 */
export function attemptAvailability(
    quiz: Pick<Assessment, "status" | "maxAttempts" | "dueAt" | "acceptingAttempts">,
    attempts: AttemptResult[],
    now: number = Date.now(),
): AttemptAvailability {
    const used = attempts.length;
    const max = quiz.maxAttempts;
    const remaining = Math.max(0, max - used);
    const summary = { used, max, remaining, usedText: `${used} of ${max} attempts used` };

    const open = attempts.find((a) => canResume(a, now));
    if (open) return { ...summary, action: { kind: "resume", attemptId: open.attemptId } };

    if (!quiz.acceptingAttempts) {
        if (quiz.status === "CLOSED") return { ...summary, action: blocked("CLOSED") };
        if (quiz.dueAt !== null && now >= Date.parse(quiz.dueAt)) return { ...summary, action: blocked("PAST_DUE") };
        return { ...summary, action: blocked("NOT_OPEN") };
    }
    if (remaining === 0) return { ...summary, action: blocked("NO_ATTEMPTS_LEFT") };
    return { ...summary, action: { kind: "start" } };
}
