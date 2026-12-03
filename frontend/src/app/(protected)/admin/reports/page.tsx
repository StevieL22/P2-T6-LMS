"use client";

import { useEffect, useState } from "react";

import ReportsSummary from "@/components/reports/ReportsSummary";
import { getReportSummary } from "@/services/report-service";
import type { ReportSummary } from "@/types/report";

// admin reports page (Sprint 1). Admin only access comes from M1's (protected) layout

export default function AdminReportsPage() {
    const [summary, setSummary] = useState<ReportSummary | null>(null);
    const [error, setError] = useState<string | null>(null);
    // Bump to re-fetch
    const [reloadKey, setReloadKey] = useState(0);
    const [loadedKey, setLoadedKey] = useState(-1);
    const loading = loadedKey !== reloadKey;
    useEffect(() => {
        let cancelled = false;
        getReportSummary()
            .then((data) => {
                if (cancelled) return;
                setSummary(data);
                setError(null);
            })
            .catch(() => {
                if (!cancelled) setError("Unable to load the report. Please try again.");
            })
            .finally(() => {
                if (!cancelled) setLoadedKey(reloadKey);
            });
        return () => {
            cancelled = true;
        };
    }, [reloadKey]);

    const reload = () => setReloadKey((key) => key + 1);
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
                <ReportsSummary summary={summary} />
            ) : (
                <p className="text-sm text-gray-500">Loading report...</p>
            )}
        </main>
    );
}
