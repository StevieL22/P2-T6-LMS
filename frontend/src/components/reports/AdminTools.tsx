"use client";

import Link from "next/link";
import { useState } from "react";
import type { FormEvent } from "react";

import { broadcast } from "@/services/report-service";
import type { Priority } from "@/types/notification";
import type { AtRiskLearner, Audience, AuditEntry } from "@/types/report";

const inputClass = "w-full rounded-md border border-gray-300 px-3 py-2 text-sm";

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
        <section aria-label="Send announcement" className="rounded-lg border border-gray-200 bg-white p-4">
            <h2 className="text-sm font-semibold text-gray-900">Send announcement</h2>
            <form onSubmit={handleSubmit} noValidate className="mt-3 space-y-3">
                <div className="grid grid-cols-2 gap-3">
                    <label className="text-sm text-gray-700">
                        Audience
                        <select value={audience} onChange={(e) => setAudience(e.target.value as Audience)} className={inputClass}>
                            <option value="ALL">Everyone</option>
                            <option value="LEARNER">Learners</option>
                            <option value="TRAINER">Trainers</option>
                            <option value="ADMIN">Admins</option>
                        </select>
                    </label>
                    <label className="text-sm text-gray-700">
                        Priority
                        <select value={priority} onChange={(e) => setPriority(e.target.value as Priority)} className={inputClass}>
                            <option value="HIGH">High</option>
                            <option value="MEDIUM">Medium</option>
                            <option value="LOW">Low</option>
                        </select>
                    </label>
                </div>
                <label className="block text-sm text-gray-700">
                    Title
                    <input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={120} className={inputClass} />
                </label>
                <label className="block text-sm text-gray-700">
                    Message
                    <textarea value={message} onChange={(e) => setMessage(e.target.value)} maxLength={500} rows={3} className={inputClass} />
                </label>
                {formError && <p role="alert" className="text-sm text-red-700">{formError}</p>}
                {status === "error" && <p role="alert" className="text-sm text-red-700">Could not send. Please try again.</p>}
                {status === "sent" && (
                    <p role="status" className="text-sm text-green-700">
                        Sent to {sentCount} users.{" "}
                        <Link href="/notifications" className="font-medium underline">Open notifications</Link>
                    </p>
                )}
                <button
                    type="submit"
                    disabled={status === "sending"}
                    className="rounded-md bg-gray-900 px-4 py-2 text-sm font-medium text-white disabled:bg-gray-400"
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
                message: `You scored ${learner.lastScore}% on ${learner.assessmentTitle}. ${learner.attemptsLeft} attempts left.`,
            });
            setNotified((current) => ({ ...current, [learner.userId]: "sent" }));
            onSent?.();
        } catch {
            setNotified((current) => ({ ...current, [learner.userId]: "error" }));
        }
    }

    return (
        <section aria-label="At risk learners" className="rounded-lg border border-gray-200 bg-white p-4">
            <h2 className="text-sm font-semibold text-gray-900">At risk learners</h2>
            {learners.length === 0 ? (
                <p className="mt-2 text-sm text-gray-500">No learners are failing right now.</p>
            ) : (
                <table className="mt-2 w-full text-sm">
                    <thead>
                        <tr className="text-left text-xs text-gray-500">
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
                                <tr key={`${learner.userId}-${learner.assessmentId}`} data-testid="at-risk-row" className="border-t border-gray-100">
                                    <td className="py-2 text-gray-900">{learner.firstName} {learner.lastName}</td>
                                    <td className="py-2 text-gray-700">{learner.assessmentTitle}</td>
                                    <td className="py-2 text-gray-700">{learner.lastScore}% (pass {learner.passingScore}%)</td>
                                    <td className={`py-2 font-medium ${learner.attemptsLeft <= 1 ? "text-red-700" : "text-gray-700"}`}>
                                        {learner.attemptsLeft}
                                    </td>
                                    <td className="py-2 text-right">
                                        <button
                                            type="button"
                                            onClick={() => nudge(learner)}
                                            disabled={state === "sending" || state === "sent"}
                                            className="rounded-md border border-gray-300 px-2 py-1 text-xs font-medium text-gray-700 hover:bg-gray-50 disabled:text-gray-400"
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
        <section aria-label="Recent admin activity" className="rounded-lg border border-gray-200 bg-white p-4">
            <h2 className="text-sm font-semibold text-gray-900">Recent admin activity</h2>
            {entries.length === 0 ? (
                <p className="mt-2 text-sm text-gray-500">No admin actions recorded yet.</p>
            ) : (
                <ul className="mt-2 divide-y divide-gray-100 text-sm">
                    {entries.map((entry) => (
                        <li key={entry.auditId} data-testid="audit-row" className="flex items-start justify-between gap-4 py-2">
                            <div>
                                <p className="text-gray-900">{entry.detail}</p>
                                <p className="text-xs text-gray-500">{entry.adminName} · {entry.action}</p>
                            </div>
                            <time dateTime={entry.createdAt} className="shrink-0 text-xs text-gray-500">
                                {new Date(entry.createdAt).toLocaleString("en-US")}
                            </time>
                        </li>
                    ))}
                </ul>
            )}
        </section>
    );
}
