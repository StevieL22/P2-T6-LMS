"use client";

import { useEffect, useState } from "react";

import { AtRiskLearners, AuditLog, BroadcastForm } from "@/components/reports/AdminTools";
import { CourseReports, LearnerReports } from "@/components/reports/ReportTables";
import ReportsSummary from "@/components/reports/ReportsSummary";
import { getAtRiskLearners, getAuditLog, getCourseReports, getLearnerReports, getReportSummary } from "@/services/report-service";
import { getApiErrorMessage } from "@/lib/api-error";
import type { AtRiskLearner, AuditEntry, CourseReport, LearnerReport, ReportSummary } from "@/types/report";

// Admin reports page for Sprint 1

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
    const reloadAudit = () => {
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
            <div className="mb-6 flex items-center justify-between">
                <div>
                    <h1 className="text-2xl font-bold text-gray-900">Reports</h1>
                    <p className="text-sm text-gray-500">
                        {summary ? `Updated ${new Date(summary.generatedAt).toLocaleString("en-US")}` : "LMS activity at a glance."}
                    </p>
                </div>
                <button
                    type="button"
                    onClick={reload}
                    disabled={loading}
                    className="rounded-md border border-gray-300 bg-white px-3 py-1.5 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:text-gray-400"
                >
                    Refresh
                </button>
            </div>

            {error ? (
                <div role="alert" className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm">
                    <p className="text-red-700">{error}</p>
                    <button type="button" onClick={reload} className="mt-2 font-medium text-blue-700 hover:underline">
                        Retry
                    </button>
                </div>
            ) : summary ? (
                <div className="space-y-6">
                    <ReportsSummary summary={summary} />
                    <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
                        <AtRiskLearners learners={atRisk} onSent={reloadAudit} />
                        <BroadcastForm onSent={reloadAudit} />
                    </div>
                    <CourseReports courses={courses} />
                    <LearnerReports learners={learners} />
                    <AuditLog entries={audit} />
                </div>
            ) : (
                <p className="text-sm text-gray-500">Loading report...</p>
            )}
        </main>
    );
}
