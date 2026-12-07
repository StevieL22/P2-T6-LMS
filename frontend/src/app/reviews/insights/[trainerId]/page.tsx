"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { Suspense } from "react";

import ReviewCategoryBar from "@/components/reviews/atoms/ReviewCategoryBar";
import {
    ReviewNeedsAttentionBadge,
    ReviewRequestStatusPill,
    ReviewTrendBadge,
} from "@/components/reviews/molecules/ReviewFeedbackBadges";
import { ReviewEmpty, ReviewErrorBox, ReviewLoading } from "@/components/reviews/molecules/ReviewStates";
import { formatReviewDate, reviewUi } from "@/components/reviews/review-ui";
import ReviewRoleGate from "@/components/reviews/ReviewRoleGate";
import { useReviewQuery } from "@/components/reviews/useReviewQuery";
import { getTrainerInsightDetail } from "@/services/review-trainer-feedback-service";
import type { AdminFeedbackRequest } from "@/types/review-trainer-feedback";
import { FEEDBACK_CATEGORIES } from "@/types/review-trainer-feedback";

/** /reviews/insights/[trainerId] - admin, READ-ONLY detail: every request and every answer WITH the learner's name. */
export default function TrainerInsightDetailPage() {
    return (
        <ReviewRoleGate roles={["ADMIN"]}>
            <Suspense fallback={<ReviewLoading />}>
                <TrainerInsightDetailContent />
            </Suspense>
        </ReviewRoleGate>
    );
}

const show = (value: number | null) => (value === null ? "-" : String(value));

function TrainerInsightDetailContent() {
    const params = useParams<{ trainerId: string }>();
    const trainerId = Number(params.trainerId);
    const { data, error, reload } = useReviewQuery(`insight-${trainerId}`, () => getTrainerInsightDetail(trainerId));
    const back = <Link href="/reviews/insights" className={reviewUi.link}>Back to Trainer insights</Link>;

    if (error) return <ReviewErrorBox message={error.message} onRetry={reload}>{back}</ReviewErrorBox>;
    if (!data) return <ReviewLoading label="Loading trainer feedback..." />;
    const { trainer, requests } = data;

    return (
        <div className="space-y-6">
            {back}
            <div className="flex flex-wrap items-center gap-3">
                <h1 className={reviewUi.heading}>{trainer.trainerName}</h1>
                {trainer.needsAttention && <ReviewNeedsAttentionBadge />}
                <ReviewTrendBadge trend={trainer.trend} delta={trainer.trendDelta} />
            </div>
            <p className={reviewUi.muted}>
                Read-only view: admins can see who answered, but feedback cannot be edited or deleted.
            </p>

            <section className={`${reviewUi.card} grid gap-6 md:grid-cols-[auto_1fr]`} aria-label="Summary">
                <div className="text-center md:pr-6">
                    <p className="text-5xl font-bold text-primary">{trainer.averages.overall?.toFixed(1) ?? "-"}</p>
                    <p className={reviewUi.muted}>{trainer.responseCount} responses, {trainer.requestCount} requests</p>
                </div>
                <div className="space-y-2">
                    {FEEDBACK_CATEGORIES.map(({ key, label }) => <ReviewCategoryBar key={key} label={label} value={trainer.averages[key]} />)}
                </div>
            </section>

            {requests.length === 0 ? <ReviewEmpty title="No feedback requests yet." />
                : requests.map((request) => <RequestAnswers key={request.requestId} request={request} />)}
        </div>
    );
}

function RequestAnswers({ request }: { request: AdminFeedbackRequest }) {
    return (
        <section className={`${reviewUi.card} space-y-3`} aria-label={`Request ${request.requestId}`}>
            <header className="flex flex-wrap items-start justify-between gap-2">
                <div>
                    <h2 className={reviewUi.sectionTitle}>{request.courseName}</h2>
                    <p className={reviewUi.muted}>
                        Asked {formatReviewDate(request.createdAt)}
                        {request.closedAt ? ` - closed ${formatReviewDate(request.closedAt)}` : ""} - {request.responseCount} responses,
                        overall {request.averages.overall?.toFixed(1) ?? "-"}
                    </p>
                    {request.message && <p className="text-sm italic text-text-secondary">&ldquo;{request.message}&rdquo;</p>}
                </div>
                <ReviewRequestStatusPill status={request.status} />
            </header>
            {request.responses.length === 0 ? <p className={reviewUi.muted}>No answers yet.</p> : (
                <div className="overflow-x-auto">
                    <table aria-label={`Answers to request ${request.requestId}`} className="w-full text-left text-sm">
                        <thead className="bg-surface-subtle text-xs uppercase text-muted">
                            <tr>
                                <th className="px-3 py-2">Learner</th>
                                <th className="px-3 py-2">Overall</th>
                                {FEEDBACK_CATEGORIES.map((c) => <th key={c.key} className="px-3 py-2">{c.label}</th>)}
                                <th className="px-3 py-2">Comment</th>
                                <th className="px-3 py-2">Date</th>
                            </tr>
                        </thead>
                        <tbody>
                            {request.responses.map((a) => (
                                <tr key={a.responseId} className="border-t border-border align-top">
                                    <td className="px-3 py-2">
                                        <span className="font-semibold">{a.learnerName}</span>
                                        {a.learnerEmail && <span className="block text-xs text-muted">{a.learnerEmail}</span>}
                                    </td>
                                    <td className="px-3 py-2 font-bold text-primary">{a.overall}</td>
                                    {FEEDBACK_CATEGORIES.map((c) => <td key={c.key} className="px-3 py-2">{show(a[c.key])}</td>)}
                                    <td className="px-3 py-2">{a.comment ?? <span className="text-muted">-</span>}</td>
                                    <td className="px-3 py-2 whitespace-nowrap">{formatReviewDate(a.createdAt)}</td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
            )}
        </section>
    );
}
