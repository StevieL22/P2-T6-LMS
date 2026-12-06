"use client";

import Link from "next/link";
import { useState } from "react";

import { ReviewNeedsAttentionBadge, ReviewTrendBadge } from "@/components/reviews/molecules/ReviewFeedbackBadges";
import ReviewStatCard from "@/components/reviews/molecules/ReviewStatCard";
import { ReviewEmpty, ReviewErrorBox, ReviewLoading } from "@/components/reviews/molecules/ReviewStates";
import { formatReviewDate, reviewUi } from "@/components/reviews/review-ui";
import ReviewRoleGate from "@/components/reviews/ReviewRoleGate";
import { useReviewQuery } from "@/components/reviews/useReviewQuery";
import { getTrainerCourses } from "@/services/review-service";
import { getTrainerInsights } from "@/services/review-trainer-feedback-service";
import type { InsightFilters, TrainerInsight } from "@/types/review-trainer-feedback";
import { FEEDBACK_CATEGORIES } from "@/types/review-trainer-feedback";

/** /reviews/insights - admin, READ-ONLY: every trainer's private feedback at a glance. No edit/delete actions. */
export default function TrainerInsightsPage() {
    return (
        <ReviewRoleGate roles={["ADMIN"]}>
            <TrainerInsights />
        </ReviewRoleGate>
    );
}

const show = (value: number | null) => (value === null ? "-" : value.toFixed(1));

function TrainerInsights() {
    const [filters, setFilters] = useState<InsightFilters>({ courseId: null, from: "", to: "", flaggedOnly: false });
    const badRange = Boolean(filters.from && filters.to && filters.from > filters.to);
    const courses = useReviewQuery("insight-courses", getTrainerCourses);
    const insights = useReviewQuery(`insights-${JSON.stringify(filters)}`,
        () => (badRange ? Promise.resolve(null) : getTrainerInsights(filters)));
    const set = (patch: Partial<InsightFilters>) => setFilters((f) => ({ ...f, ...patch }));
    const rows = insights.data ?? [];

    return (
        <div className="space-y-6">
            <div>
                <h1 className={reviewUi.heading}>Trainer insights</h1>
                <p className={reviewUi.muted}>
                    Private teaching feedback for every trainer. Read-only: feedback cannot be edited or deleted here.
                </p>
            </div>

            <div className="grid gap-4 sm:grid-cols-3">
                <ReviewStatCard label="Trainers" value={rows.length} />
                <ReviewStatCard label="Needs attention" value={rows.filter((r) => r.needsAttention).length} tone="red" />
                <ReviewStatCard label="Responses" value={rows.reduce((sum, r) => sum + r.responseCount, 0)} tone="green" />
            </div>

            <form className={`${reviewUi.card} flex flex-wrap items-end gap-4`} aria-label="Filters" onSubmit={(e) => e.preventDefault()}>
                {courses.data && (
                    <label className="text-sm font-semibold text-text">Course
                        <select className={`${reviewUi.input} mt-1 block min-w-48`} value={filters.courseId ?? ""}
                                onChange={(e) => set({ courseId: e.target.value ? Number(e.target.value) : null })}>
                            <option value="">All courses</option>
                            {courses.data.map((c) => <option key={c.courseId} value={c.courseId}>{c.courseName}</option>)}
                        </select>
                    </label>
                )}
                <label className="text-sm font-semibold text-text">From
                    <input type="date" className={`${reviewUi.input} mt-1 block`} value={filters.from ?? ""} onChange={(e) => set({ from: e.target.value })} />
                </label>
                <label className="text-sm font-semibold text-text">To
                    <input type="date" className={`${reviewUi.input} mt-1 block`} value={filters.to ?? ""} onChange={(e) => set({ to: e.target.value })} />
                </label>
                <label className="flex items-center gap-2 pb-3 text-sm font-semibold text-text">
                    <input type="checkbox" checked={Boolean(filters.flaggedOnly)} onChange={(e) => set({ flaggedOnly: e.target.checked })} />
                    Flagged only
                </label>
            </form>

            {badRange ? (
                <ReviewErrorBox message="'From' must be on or before 'To'." />
            ) : insights.error ? (
                <ReviewErrorBox message={insights.error.message} onRetry={insights.reload} />
            ) : !insights.data ? (
                <ReviewLoading label="Loading trainer insights..." />
            ) : rows.length === 0 ? (
                <ReviewEmpty title="No trainers match these filters." />
            ) : (
                <InsightTable rows={rows} />
            )}
        </div>
    );
}

function InsightTable({ rows }: { rows: TrainerInsight[] }) {
    return (
        <div className="overflow-x-auto rounded-xl border border-border bg-surface">
            <table aria-label="Trainer insights" className="w-full text-left text-sm">
                <thead className="bg-surface-subtle text-xs uppercase text-muted">
                    <tr>
                        <th className="px-4 py-3">Trainer</th>
                        <th className="px-3 py-3">Requests</th>
                        <th className="px-3 py-3">Responses</th>
                        <th className="px-3 py-3">Overall</th>
                        {FEEDBACK_CATEGORIES.map((c) => <th key={c.key} className="px-3 py-3">{c.label}</th>)}
                        <th className="px-3 py-3">Last request</th>
                        <th className="px-3 py-3">Trend</th>
                        <th className="px-3 py-3">Status</th>
                    </tr>
                </thead>
                <tbody>
                    {rows.map((row) => (
                        <tr key={row.trainerId} className={`border-t border-border ${row.needsAttention ? "bg-danger-soft/40" : ""}`}>
                            <td className="px-4 py-3">
                                <Link href={`/reviews/insights/${row.trainerId}`} className={reviewUi.link}>{row.trainerName}</Link>
                                <span className="block text-xs text-muted">{row.courseCount} course{row.courseCount === 1 ? "" : "s"}</span>
                            </td>
                            <td className="px-3 py-3">{row.requestCount}</td>
                            <td className="px-3 py-3">{row.responseCount}</td>
                            <td className="px-3 py-3 font-bold text-primary" aria-label={`Overall average ${show(row.averages.overall)}`}>
                                {show(row.averages.overall)}
                            </td>
                            {FEEDBACK_CATEGORIES.map((c) => <td key={c.key} className="px-3 py-3">{show(row.averages[c.key])}</td>)}
                            <td className="px-3 py-3 whitespace-nowrap">{row.lastRequestAt ? formatReviewDate(row.lastRequestAt) : "-"}</td>
                            <td className="px-3 py-3"><ReviewTrendBadge trend={row.trend} delta={row.trendDelta} /></td>
                            <td className="px-3 py-3">{row.needsAttention ? <ReviewNeedsAttentionBadge /> : <span className="text-muted">OK</span>}</td>
                        </tr>
                    ))}
                </tbody>
            </table>
        </div>
    );
}
