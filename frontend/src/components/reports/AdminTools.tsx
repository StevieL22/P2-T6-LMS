"use client";

import Link from "next/link";
import { useState } from "react";
import type { FormEvent } from "react";

import { timeAgo } from "@/components/notifications/NotificationItem";
import { broadcast } from "@/services/report-service";
import type { Priority } from "@/types/notification";
import type { AtRiskLearner, Audience, AuditEntry } from "@/types/report";

const inputClass = "form-control mt-1 text-sm";
const labelClass = "block text-sm font-medium text-text-secondary";
export const smallButtonClass =
    "inline-flex min-h-9 items-center justify-center rounded-md border border-border bg-surface px-3 text-sm font-semibold " +
    "transition-colors hover:bg-primary-soft disabled:cursor-not-allowed disabled:opacity-60 disabled:hover:bg-surface";

// Plural aware attempts text
function attemptsText(left: number): string {
    if (left < 0) return "You may try again.";
    if (left === 0) return "No attempts left. Please contact your trainer.";
    return `${left} attempt${left === 1 ? "" : "s"} left.`;
}

/** Admin announcement with chosen priority */
export function BroadcastForm({ onSent }: { onSent?: () => void }) {
    const [audience, setAudience] = useState<Audience>("LEARNER");
    const [priority, setPriority] = useState<Priority>("MEDIUM");
    const [title, setTitle] = useState("");
    const [message, setMessage] = useState("");
    const [status, setStatus] = useState<"idle" | "sending" | "sent" | "error">("idle");
    const [sentCount, setSentCount] = useState(0);
    const [formError, setFormError] = useState<string | null>(null);

    async function handleSubmit(event: FormEvent) {
        event.preventDefault();
        if (!title.trim() || !message.trim()) {
            setFormError("Title and message are required.");
            return;
        }
        setFormError(null);
        setStatus("sending");
        try {
            const result = await broadcast({ audience, priority, title: title.trim(), message: message.trim() });
            setSentCount(result.sent);
            setStatus("sent");
            setTitle("");
            setMessage("");
            onSent?.();
        } catch {
            setStatus("error");
        }
    }

    return (
        <section aria-label="Send announcement" className="ui-card p-5">
            <h2 className="text-base font-semibold text-text">Send announcement</h2>
            <p className="mt-0.5 text-sm text-muted">Everyone in the group gets it in their bell.</p>
            <form onSubmit={handleSubmit} noValidate className="mt-4 space-y-4">
                <div className="grid grid-cols-2 gap-3">
                    <label className={labelClass}>
                        Audience
                        <select value={audience} onChange={(e) => setAudience(e.target.value as Audience)} className={inputClass}>
                            <option value="ALL">Everyone</option>
                            <option value="LEARNER">Learners</option>
                            <option value="TRAINER">Trainers</option>
                            <option value="ADMIN">Admins</option>
                        </select>
                    </label>
                    <label className={labelClass}>
                        Priority
                        <select value={priority} onChange={(e) => setPriority(e.target.value as Priority)} className={inputClass}>
                            <option value="HIGH">High</option>
                            <option value="MEDIUM">Medium</option>
                            <option value="LOW">Low</option>
                        </select>
                    </label>
                </div>
                <label className={labelClass}>
                    Title
                    <input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={120} className={inputClass} />
                </label>
                <label className={labelClass}>
                    Message
                    <textarea value={message} onChange={(e) => setMessage(e.target.value)} maxLength={500} rows={3} className={inputClass} />
                </label>
                {formError && <p role="alert" className="text-sm text-danger">{formError}</p>}
                {status === "error" && <p role="alert" className="text-sm text-danger">Could not send. Please try again.</p>}
                {status === "sent" && (
                    <p role="status" className="rounded-md bg-success-soft px-3 py-2 text-sm text-success">
                        Sent to {sentCount} {sentCount === 1 ? "user" : "users"}.{" "}
                        <Link href="/notifications" className="font-medium underline">Open notifications</Link>
                    </p>
                )}
                <button
                    type="submit"
                    disabled={status === "sending"}
                    className="ui-button ui-button--primary px-6"
                >
                    {status === "sending" ? "Sending..." : "Send"}
                </button>
            </form>
        </section>
    );
}

const rowKey = (learner: AtRiskLearner) => `${learner.userId}-${learner.assessmentId}`;
interface AtRiskLearnersProps {
    learners: AtRiskLearner[];
    onSent?: () => void;
}

/** Failing learners with Notify button */
export function AtRiskLearners({ learners, onSent }: AtRiskLearnersProps) {
    // Keyed by learner and quiz
    const [notified, setNotified] = useState<Record<string, "sending" | "sent" | "error">>({});
    const [sentTimes, setSentTimes] = useState<Record<string, string>>({});

    async function notifyLearner(learner: AtRiskLearner) {
        const key = rowKey(learner);
        setNotified((current) => ({ ...current, [key]: "sending" }));
        try {
            await broadcast({
                userIds: [learner.userId],
                priority: learner.attemptsLeft <= 1 ? "HIGH" : "MEDIUM",
                title: "Your quiz needs attention",
                message: `You scored ${learner.lastScore}% on ${learner.assessmentTitle}. ${attemptsText(learner.attemptsLeft)}`,
            });
            setNotified((current) => ({ ...current, [key]: "sent" }));
            setSentTimes((current) => ({ ...current, [key]: new Date().toISOString() }));
            onSent?.();
        } catch {
            setNotified((current) => ({ ...current, [key]: "error" }));
        }
    }

    return (
        <section aria-label="At risk learners" className="ui-card overflow-hidden">
            <div className="flex items-start justify-between gap-4 px-5 pb-3 pt-4">
                <div>
                    <h2 className="text-base font-semibold text-text">At risk learners</h2>
                    <p className="mt-0.5 text-sm text-muted">Latest quiz attempt is below the pass mark.</p>
                </div>
                {learners.length > 0 && (
                    <span className="shrink-0 rounded-full bg-danger-soft px-2.5 py-0.5 text-sm font-semibold text-danger tabular-nums">
                        {learners.length}
                    </span>
                )}
            </div>
            {learners.length === 0 ? (
                <p className="px-5 pb-5 text-sm text-muted">No learners are failing right now.</p>
            ) : (
                <div className="overflow-x-auto">
                    <table className="w-full min-w-[26rem] text-sm">
                        <thead>
                            <tr className="border-y border-border bg-surface-subtle text-left text-xs text-muted">
                                <th scope="col" className="py-2.5 pl-5 pr-3 font-medium">Learner</th>
                                <th scope="col" className="px-3 py-2.5 font-medium">Last score</th>
                                <th scope="col" className="px-3 py-2.5 font-medium">Attempts left</th>
                                <th scope="col" className="py-2.5 pl-3 pr-5"><span className="sr-only">Action</span></th>
                            </tr>
                        </thead>
                        <tbody className="divide-y divide-border">
                            {learners.map((learner) => {
                                const state = notified[rowKey(learner)];
                                const sentAt = sentTimes[rowKey(learner)] ?? learner.notifiedAt;
                                const done = sentAt != null && state !== "sending" && state !== "error";
                                return (
                                    <tr key={rowKey(learner)} data-testid="at-risk-row">
                                        <td className="py-3 pl-5 pr-3">
                                            <span className="block font-medium text-text">{learner.firstName} {learner.lastName}</span>
                                            <span className="block text-xs text-muted">{learner.assessmentTitle}</span>
                                        </td>
                                        <td className="px-3 py-3">
                                            <ScoreGauge score={learner.lastScore} pass={learner.passingScore} />
                                        </td>
                                        <td className="px-3 py-3">
                                            <AttemptsPill left={learner.attemptsLeft} />
                                        </td>
                                        <td className="py-3 pl-3 pr-5 text-right">
                                            <button
                                                type="button"
                                                onClick={() => notifyLearner(learner)}
                                                disabled={state === "sending" || done}
                                                className={`${smallButtonClass} ${done ? "text-muted" : "text-primary"}`}
                                            >
                                                {done ? "Notified" : state === "sending" ? "Sending..." : state === "error" ? "Retry" : "Notify"}
                                            </button>
                                            {done && sentAt && (
                                                <span className="mt-1 block text-xs text-muted">{timeAgo(sentAt)}</span>
                                            )}
                                        </td>
                                    </tr>
                                );
                            })}
                        </tbody>
                    </table>
                </div>
            )}
        </section>
    );
}

// Score against the pass mark
function ScoreGauge({ score, pass }: { score: number; pass: number }) {
    return (
        <div className="w-28 whitespace-nowrap">
            <span className="font-semibold text-danger tabular-nums">{score}%</span>
            <span className="ml-1.5 text-xs text-muted">needs {pass}%</span>
            <div aria-hidden="true" className="relative mt-1.5 h-1.5 rounded-full bg-surface-subtle ring-1 ring-inset ring-border">
                <div className="h-full rounded-full bg-danger" style={{ width: `${Math.min(100, score)}%` }} />
                <span className="absolute -top-1 h-3.5 w-0.5 rounded bg-primary" style={{ left: `${Math.min(100, pass)}%` }} />
            </div>
        </div>
    );
}

// Minus one means unlimited
function AttemptsPill({ left }: { left: number }) {
    const style = left < 0 ? "bg-surface-subtle text-muted" : left <= 1 ? "bg-danger-soft text-danger" : "bg-warning-soft text-warning";
    return (
        <span className={`inline-block rounded-full px-2.5 py-0.5 text-xs font-semibold tabular-nums ${style}`}>
            {left < 0 ? "Unlimited" : left === 0 ? "None left" : `${left} left`}
        </span>
    );
}

// Readable name per audit action
const ACTION_LABELS: Record<string, { label: string; className: string }> = {
    NOTIFY: { label: "Notify", className: "bg-primary-soft text-primary" },
    BROADCAST: { label: "Announcement", className: "bg-surface-subtle text-text-secondary ring-1 ring-inset ring-border" },
};

/** Saved admin actions newest first */
export function AuditLog({ entries }: { entries: AuditEntry[] }) {
    return (
        <section aria-label="Recent admin activity" className="ui-card p-5">
            <h2 className="text-base font-semibold text-text">Recent admin activity</h2>
            <p className="mt-0.5 text-sm text-muted">Every Notify and announcement is saved here.</p>
            {entries.length === 0 ? (
                <p className="mt-3 text-sm text-muted">No admin actions recorded yet.</p>
            ) : (
                <ul className="mt-3 divide-y divide-border text-sm">
                    {entries.map((entry) => {
                        const action = ACTION_LABELS[entry.action] ?? { label: entry.action, className: "bg-surface-subtle text-muted" };
                        return (
                            <li key={entry.auditId} data-testid="audit-row" className="flex items-start gap-3 py-3">
                                <span className={`mt-0.5 w-28 shrink-0 rounded-full px-2.5 py-0.5 text-center text-xs font-semibold ${action.className}`}>
                                    {action.label}
                                </span>
                                <div className="min-w-0">
                                    <p className="text-text">{entry.detail}</p>
                                    <p className="mt-0.5 text-xs text-muted">
                                        By {entry.adminName},{" "}
                                        <time dateTime={entry.createdAt} title={new Date(entry.createdAt).toLocaleString("en-US")}>
                                            {timeAgo(entry.createdAt)}
                                        </time>
                                    </p>
                                </div>
                            </li>
                        );
                    })}
                </ul>
            )}
        </section>
    );
}
