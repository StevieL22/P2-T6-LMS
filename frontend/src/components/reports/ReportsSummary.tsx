import type { ReportSummary } from "@/types/report";

const formatNumber = (value: number) => value.toLocaleString("en-US");
const formatPercent = (value: number) => `${value.toFixed(1)}%`;

/** Thin bar for a percentage */
function Meter({ value, label }: { value: number; label: string }) {
    const width = Math.max(0, Math.min(100, value));
    return (
        <div role="meter" aria-label={label} aria-valuenow={value} aria-valuemin={0} aria-valuemax={100}
            className="mt-3 h-1.5 overflow-hidden rounded-full bg-primary-soft">
            <div className="h-full rounded-full bg-primary" style={{ width: `${width}%` }} />
        </div>
    );
}

interface StatProps {
    label: string;
    value: string;
    hint?: string;
    rate?: number;
}

function Stat({ label, value, hint, rate }: StatProps) {
    return (
        <div data-testid="stat-card" className="bg-surface px-5 py-4">
            <p className="text-sm text-muted">{label}</p>
            <p className="mt-1 text-3xl font-bold tracking-tight text-primary tabular-nums">{value}</p>
            {hint && <p className="mt-1 text-xs text-muted">{hint}</p>}
            {rate !== undefined && <Meter value={rate} label={label} />}
        </div>
    );
}

// Role colours from site palette
const ROLE_STYLES = {
    ADMIN: { label: "Admin", swatch: "bg-primary" },
    TRAINER: { label: "Trainer", swatch: "bg-[var(--focus)]" },
    LEARNER: { label: "Learner", swatch: "bg-[#c9d5ee]" },
} as const;

interface ReportsSummaryProps {
    summary: ReportSummary;
}

/** Overview numbers and role split */
export default function ReportsSummary({ summary }: ReportsSummaryProps) {
    const roles = Object.entries(summary.usersByRole) as [keyof ReportSummary["usersByRole"], number][];
    const total = Math.max(1, roles.reduce((sum, [, count]) => sum + count, 0));

    return (
        <section aria-label="Overview" className="ui-card overflow-hidden lg:grid lg:grid-cols-[1fr_15rem]">
            <div className="grid grid-cols-2 gap-px bg-border md:grid-cols-3">
                <Stat label="Users" value={formatNumber(summary.totalUsers)} />
                <Stat label="Courses" value={formatNumber(summary.totalCourses)}
                    hint={`${formatNumber(summary.publishedCourses)} published`} />
                <Stat label="Enrolments" value={formatNumber(summary.totalEnrolments)}
                    hint={`${formatNumber(summary.activeEnrolments)} active, ${formatNumber(summary.completedEnrolments)} completed`} />
                <Stat label="Completion rate" value={formatPercent(summary.completionRatePercent)} rate={summary.completionRatePercent} />
                <Stat label="Assessment attempts" value={formatNumber(summary.assessmentAttempts)} />
                <Stat label="Pass rate" value={formatPercent(summary.passRatePercent)} rate={summary.passRatePercent} />
            </div>

            <section aria-label="Users by role" className="border-t border-border bg-surface-subtle px-5 py-4 lg:border-l lg:border-t-0">
                <h2 className="text-sm font-semibold text-text">Users by role</h2>
                <div aria-hidden="true" className="mt-3 flex h-2 gap-0.5 overflow-hidden rounded-full">
                    {roles.filter(([, count]) => count > 0).map(([role, count]) => (
                        <span key={role} className={ROLE_STYLES[role].swatch} style={{ width: `${(count / total) * 100}%` }} />
                    ))}
                </div>
                <table className="mt-3 w-full text-sm">
                    <tbody>
                        {roles.map(([role, count]) => (
                            <tr key={role}>
                                <td className="py-1.5 text-text-secondary">
                                    <span aria-hidden="true" className={`mr-2 inline-block h-2.5 w-2.5 rounded-sm align-middle ${ROLE_STYLES[role].swatch}`} />
                                    {ROLE_STYLES[role].label}
                                </td>
                                <td className="py-1.5 text-right font-semibold text-text tabular-nums">{formatNumber(count)}</td>
                            </tr>
                        ))}
                    </tbody>
                </table>
            </section>
        </section>
    );
}
