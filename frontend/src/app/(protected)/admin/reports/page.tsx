"use client";

import { useEffect, useState } from "react";

import { AtRiskLearners, AuditLog, BroadcastForm } from "@/components/reports/AdminTools";
import { CourseReports, LearnerReports } from "@/components/reports/ReportTables";
import ReportsSummary from "@/components/reports/ReportsSummary";
import { getAtRiskLearners, getAuditLog, getCourseReports, getLearnerReports, getReportSummary } from "@/services/report-service";
import { useOptionalNotifications } from "@/contexts/NotificationsContext";
import { getApiErrorMessage } from "@/lib/api-error";
import type { AtRiskLearner, AuditEntry, CourseReport, LearnerReport, ReportSummary } from "@/types/report";

// Admin reports page

export default function AdminReportsPage() {
    const [summary, setSummary] = useState<ReportSummary | null>(null);
    const [atRisk, setAtRisk] = useState<AtRiskLearner[]>([]);
    const [courses, setCourses] = useState<CourseReport[]>([]);
    const [learners, setLearners] = useState<LearnerReport[]>([]);
    const [audit, setAudit] = useState<AuditEntry[]>([]);
    const [error, setError] = useState<string | null>(null);
    // Bump to fetch again
    const [reloadKey, setReloadKey] = useState(0);
    const [loadedKey, setLoadedKey] = useState(-1);
    const loading = loadedKey !== reloadKey;
    useEffect(() => {
        let cancelled = false;
        Promise.all([getReportSummary(), getAtRiskLearners(), getCourseReports(), getLearnerReports(), getAuditLog()])
            .then(([data, failing, courseRows, learnerRows, actions]) => {
                if (cancelled) return;
                setSummary(data);
                setAtRisk(failing);
                setCourses(courseRows);
                setLearners(learnerRows);
                setAudit(actions);
                setError(null);
            })
            .catch((requestError: unknown) => {
                if (!cancelled) {
                    setError(
                        getApiErrorMessage(requestError, "Unable to load the report. Please try again."),
                    );
                }
            })
            .finally(() => {
                if (!cancelled) setLoadedKey(reloadKey);
            });
        return () => {
            cancelled = true;
        };
    }, [reloadKey]);

    const reload = () => setReloadKey((key) => key + 1);
    // Refresh activity after admin actions
    const notifications = useOptionalNotifications();
    const reloadAudit = () => {
        // Admin may get it too
        void notifications?.refreshUnread();
        getAuditLog()
            .then(setAudit)
            .catch((requestError: unknown) => {
                setError(
                    getApiErrorMessage(requestError, "Unable to refresh the audit log."),
                );
            });
    };
    return (
        <main className="mx-auto max-w-5xl">
            <div className="mb-6 flex flex-wrap items-end justify-between gap-3">
                <div>
                    <h1 className="page-title">Reports</h1>
                    <p className="mt-1 text-sm text-muted">
                        {summary ? `Updated ${new Date(summary.generatedAt).toLocaleString("en-US")}` : "LMS activity at a glance."}
                    </p>
                </div>
                <button
                    type="button"
                    onClick={reload}
                    disabled={loading}
                    className="ui-button"
                >
                    {loading ? "Refreshing..." : "Refresh"}
                </button>
            </div>

            {error ? (
                <div role="alert" className="ui-card p-5 text-sm">
                    <p className="text-danger">{error}</p>
                    <button type="button" onClick={reload} className="mt-2 font-medium text-primary hover:underline">
                        Retry
                    </button>
                </div>
            ) : summary ? (
                <div className="space-y-6">
                    <ReportsSummary summary={summary} />
                    <div className="grid grid-cols-1 items-start gap-6 lg:grid-cols-5">
                        <div className="lg:col-span-3">
                            <AtRiskLearners key={loadedKey} learners={atRisk} onSent={reloadAudit} />
                        </div>
                        <div className="lg:col-span-2">
                            <BroadcastForm onSent={reloadAudit} />
                        </div>
                    </div>
                    <CourseReports courses={courses} />
                    <LearnerReports learners={learners} />
                    <AuditLog entries={audit} />
                </div>
            ) : (
                <p className="text-sm text-muted">Loading report...</p>
            )}
        </main>
    );
}
