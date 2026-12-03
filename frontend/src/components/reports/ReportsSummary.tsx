import type { ReportSummary } from "@/types/report";

const formatNumber = (value: number) => value.toLocaleString("en-US");
const formatPercent = (value: number) => `${value.toFixed(1)}%`;

interface StatCardProps {
    label: string;
    value: string;
    hint?: string;
}

// One card; only used by ReportsSummary, so it lives here
function StatCard({ label, value, hint }: StatCardProps) {
    return (
        <div data-testid="stat-card" className="rounded-lg border border-gray-200 bg-white p-4">
            <p className="text-sm text-gray-500">{label}</p>
            <p className="mt-1 text-2xl font-semibold text-gray-900">{value}</p>
            {hint && <p className="mt-1 text-xs text-gray-500">{hint}</p>}
        </div>
    );
}

interface ReportsSummaryProps {
    summary: ReportSummary;
}

/** Admin KPI cards plus a users-by-role breakdown. Display only; the page fetches the data. */
export default function ReportsSummary({ summary }: ReportsSummaryProps) {
    const roles = Object.entries(summary.usersByRole) as [keyof ReportSummary["usersByRole"], number][];

    return (
        <div className="space-y-6">
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
                <StatCard label="Users" value={formatNumber(summary.totalUsers)} />
                <StatCard
                    label="Courses"
                    value={formatNumber(summary.totalCourses)}
                    hint={`${formatNumber(summary.publishedCourses)} published`}
                />
                <StatCard
                    label="Enrolments"
                    value={formatNumber(summary.totalEnrolments)}
                    hint={`${formatNumber(summary.activeEnrolments)} active, ${formatNumber(summary.completedEnrolments)} completed`}
                />
                <StatCard label="Completion rate" value={formatPercent(summary.completionRatePercent)} />
                <StatCard label="Assessment attempts" value={formatNumber(summary.assessmentAttempts)} />
                <StatCard label="Pass rate" value={formatPercent(summary.passRatePercent)} />
            </div>

            <section aria-label="Users by role" className="rounded-lg border border-gray-200 bg-white p-4">
                <h2 className="text-sm font-semibold text-gray-900">Users by role</h2>
                <table className="mt-2 w-full text-sm">
                    <tbody>
                        {roles.map(([role, count]) => (
                            <tr key={role} className="border-t border-gray-100">
                                <td className="py-2 text-gray-700">{role.charAt(0) + role.slice(1).toLowerCase()}</td>
                                <td className="py-2 text-right font-medium text-gray-900">{formatNumber(count)}</td>
                            </tr>
                        ))}
                    </tbody>
                </table>
            </section>
        </div>
    );
}
