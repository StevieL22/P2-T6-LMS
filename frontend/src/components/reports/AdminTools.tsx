"use client";

import Link from "next/link";
import { useState } from "react";
import type { FormEvent } from "react";

import { broadcast } from "@/services/report-service";
import type { Priority } from "@/types/notification";
import type { AtRiskLearner, Audience, AuditEntry } from "@/types/report";

const inputClass = "form-control text-sm";

// Plural aware attempts text
function attemptsText(left: number): string {
    if (left <= 0) return "No attempts left. Please contact your trainer.";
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
        <section aria-label="Send announcement" className="ui-card p-4">
            <h2 className="text-sm font-semibold text-text">Send announcement</h2>
            <form onSubmit={handleSubmit} noValidate className="mt-3 space-y-3">
                <div className="grid grid-cols-2 gap-3">
                    <label className="text-sm text-text-secondary">
                        Audience
                        <select value={audience} onChange={(e) => setAudience(e.target.value as Audience)} className={inputClass}>
                            <option value="ALL">Everyone</option>
                            <option value="LEARNER">Learners</option>
                            <option value="TRAINER">Trainers</option>
                            <option value="ADMIN">Admins</option>
                        </select>
                    </label>
                    <label className="text-sm text-text-secondary">
                        Priority
                        <select value={priority} onChange={(e) => setPriority(e.target.value as Priority)} className={inputClass}>
                            <option value="HIGH">High</option>
                            <option value="MEDIUM">Medium</option>
                            <option value="LOW">Low</option>
                        </select>
                    </label>
                </div>
                <label className="block text-sm text-text-secondary">
                    Title
                    <input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={120} className={inputClass} />
                </label>
                <label className="block text-sm text-text-secondary">
                    Message
                    <textarea value={message} onChange={(e) => setMessage(e.target.value)} maxLength={500} rows={3} className={inputClass} />
                </label>
                {formError && <p role="alert" className="text-sm text-danger">{formError}</p>}
                {status === "error" && <p role="alert" className="text-sm text-danger">Could not send. Please try again.</p>}
                {status === "sent" && (
                    <p role="status" className="text-sm text-success">
                        Sent to {sentCount} {sentCount === 1 ? "user" : "users"}.{" "}
                        <Link href="/notifications" className="font-medium underline">Open notifications</Link>
                    </p>
                )}
                <button
                    type="submit"
                    disabled={status === "sending"}
                    className="ui-button ui-button--primary"
                >
                    {status === "sending" ? "Sending..." : "Send"}
                </button>
            </form>
        </section>
    );
}

interface AtRiskLearnersProps {
    learners: AtRiskLearner[];
    onSent?: () => void;
}

/** Failing learners with a nudge button */
export function AtRiskLearners({ learners, onSent }: AtRiskLearnersProps) {
    const [notified, setNotified] = useState<Record<number, "sending" | "sent" | "error">>({});

    async function nudge(learner: AtRiskLearner) {
        setNotified((current) => ({ ...current, [learner.userId]: "sending" }));
        try {
            await broadcast({
                userIds: [learner.userId],
                priority: learner.attemptsLeft <= 1 ? "HIGH" : "MEDIUM",
                title: "Your quiz needs attention",
                message: `You scored ${learner.lastScore}% on ${learner.assessmentTitle}. ${attemptsText(learner.attemptsLeft)}`,
            });
            setNotified((current) => ({ ...current, [learner.userId]: "sent" }));
            onSent?.();
        } catch {
            setNotified((current) => ({ ...current, [learner.userId]: "error" }));
        }
    }

    return (
        <section aria-label="At risk learners" className="ui-card p-4">
            <h2 className="text-sm font-semibold text-text">At risk learners</h2>
            {learners.length === 0 ? (
                <p className="mt-2 text-sm text-muted">No learners are failing right now.</p>
            ) : (
                <table className="mt-2 w-full text-sm">
                    <thead>
                        <tr className="text-left text-xs text-muted">
                            <th className="py-2 font-medium">Learner</th>
                            <th className="py-2 font-medium">Assessment</th>
                            <th className="py-2 font-medium">Last score</th>
                            <th className="py-2 font-medium">Attempts left</th>
                            <th className="py-2" />
                        </tr>
                    </thead>
                    <tbody>
                        {learners.map((learner) => {
                            const state = notified[learner.userId];
                            return (
                                <tr key={`${learner.userId}-${learner.assessmentId}`} data-testid="at-risk-row" className="border-t border-border">
                                    <td className="py-2 text-text">{learner.firstName} {learner.lastName}</td>
                                    <td className="py-2 text-text-secondary">{learner.assessmentTitle}</td>
                                    <td className="py-2 text-text-secondary">{learner.lastScore}% (pass {learner.passingScore}%)</td>
                                    <td className={`py-2 font-medium ${learner.attemptsLeft <= 1 ? "text-danger" : "text-text-secondary"}`}>
                                        {learner.attemptsLeft}
                                    </td>
                                    <td className="py-2 text-right">
                                        <button
                                            type="button"
                                            onClick={() => nudge(learner)}
                                            disabled={state === "sending" || state === "sent"}
                                            className="ui-button min-h-8 px-2 py-1 text-xs"
                                        >
                                            {state === "sent" ? "Notified" : state === "error" ? "Retry" : "Notify"}
                                        </button>
                                    </td>
                                </tr>
                            );
                        })}
                    </tbody>
                </table>
            )}
        </section>
    );
}

/** Saved admin actions newest first */
export function AuditLog({ entries }: { entries: AuditEntry[] }) {
    return (
        <section aria-label="Recent admin activity" className="ui-card p-4">
            <h2 className="text-sm font-semibold text-text">Recent admin activity</h2>
            {entries.length === 0 ? (
                <p className="mt-2 text-sm text-muted">No admin actions recorded yet.</p>
            ) : (
                <ul className="mt-2 divide-y divide-border text-sm">
                    {entries.map((entry) => (
                        <li key={entry.auditId} data-testid="audit-row" className="flex items-start justify-between gap-4 py-2">
                            <div>
                                <p className="text-text">{entry.detail}</p>
                                <p className="text-xs text-muted">{entry.adminName} · {entry.action}</p>
                            </div>
                            <time dateTime={entry.createdAt} className="shrink-0 text-xs text-muted">
                                {new Date(entry.createdAt).toLocaleString("en-US")}
                            </time>
                        </li>
                    ))}
                </ul>
            )}
        </section>
    );
}
