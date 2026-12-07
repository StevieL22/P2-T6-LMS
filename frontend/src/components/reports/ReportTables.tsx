"use client";

import type { ReactNode } from "react";

import { smallButtonClass } from "@/components/reports/AdminTools";
import type { CourseReport, LearnerReport } from "@/types/report";

interface Column<T> {
    label: string;
    // Plain value used for CSV
    value: (row: T) => string | number;
    render?: (row: T) => ReactNode;
    numeric?: boolean;
    csvOnly?: boolean;
}

// Quotes values that need escaping
export function toCsv<T>(columns: Column<T>[], rows: T[]): string {
    const cell = (value: string | number) => {
        const text = String(value);
        return /[",\n]/.test(text) ? `"${text.replace(/"/g, '""')}"` : text;
    };
    return [columns.map((column) => cell(column.label)), ...rows.map((row) => columns.map((column) => cell(column.value(row))))]
        .map((line) => line.join(","))
        .join("\n");
}

function downloadCsv(fileName: string, csv: string) {
    const url = URL.createObjectURL(new Blob([csv], { type: "text/csv" }));
    const link = document.createElement("a");
    link.href = url;
    link.download = fileName;
    link.click();
    URL.revokeObjectURL(url);
}

const percent = (value: number) => `${value.toFixed(1)}%`;

// Dash when nothing to measure
const NoData = () => <span className="text-muted" aria-label="No data">—</span>;

// Flag pass rates below sixty
const isLow = (row: { attempts: number; passRatePercent: number }) => row.attempts > 0 && row.passRatePercent < 60;

function score(row: { attempts: number; averageScore: number }) {
    return row.attempts > 0 ? percent(row.averageScore) : <NoData />;
}

function passRate(row: { attempts: number; passRatePercent: number }) {
    if (row.attempts === 0) return <NoData />;
    return <span className={isLow(row) ? "font-semibold text-danger" : "text-text"}>{percent(row.passRatePercent)}</span>;
}

// Friendly names for course status
const STATUS_STYLES: Record<string, { label: string; className: string }> = {
    AVAILABLE: { label: "Published", className: "bg-success-soft text-success" },
    PUBLISHED: { label: "Published", className: "bg-success-soft text-success" },
    DRAFT: { label: "Draft", className: "bg-surface-subtle text-muted ring-1 ring-inset ring-border" },
    ARCHIVED: { label: "Archived", className: "bg-surface-subtle text-muted ring-1 ring-inset ring-border" },
    UNAVAILABLE: { label: "Unavailable", className: "bg-warning-soft text-warning" },
};

function StatusBadge({ status }: { status: string }) {
    const style = STATUS_STYLES[status] ?? { label: status.charAt(0) + status.slice(1).toLowerCase(), className: "bg-surface-subtle text-muted" };
    return <span className={`inline-block rounded-full px-2.5 py-0.5 text-xs font-semibold ${style.className}`}>{style.label}</span>;
}

// Shared table with CSV export
function ReportTable<T>({ title, description, empty, fileName, columns, rows, rowKey, lowPass }: {
    title: string;
    description: string;
    empty: string;
    fileName: string;
    columns: Column<T>[];
    rows: T[];
    rowKey: (row: T) => number;
    lowPass: (row: T) => boolean;
}) {
    const shown = columns.filter((column) => !column.csvOnly);
    return (
        <section aria-label={title} className="ui-card overflow-hidden">
            <div className="flex items-start justify-between gap-4 px-5 pb-3 pt-4">
                <div>
                    <h2 className="text-base font-semibold text-text">{title}</h2>
                    <p className="mt-0.5 text-sm text-muted">{description}</p>
                </div>
                <button
                    type="button"
                    onClick={() => downloadCsv(fileName, toCsv(columns, rows))}
                    disabled={rows.length === 0}
                    className={`${smallButtonClass} shrink-0 text-primary`}
                >
                    Export CSV
                </button>
            </div>
            {rows.length === 0 ? (
                <p className="px-5 pb-5 text-sm text-muted">{empty}</p>
            ) : (
                <div className="overflow-x-auto">
                    <table className="w-full min-w-[40rem] text-sm">
                        <thead>
                            <tr className="border-y border-border bg-surface-subtle text-xs text-muted">
                                {shown.map((column) => (
                                    <th key={column.label} scope="col"
                                        className={`px-3 py-2.5 font-medium first:pl-5 last:pr-5 ${column.numeric ? "text-right" : "text-left"}`}>
                                        {column.label}
                                    </th>
                                ))}
                            </tr>
                        </thead>
                        <tbody className="divide-y divide-border">
                            {rows.map((row) => (
                                <tr key={rowKey(row)} data-testid="report-row" data-low={lowPass(row)}>
                                    {shown.map((column, index) => (
                                        <td key={column.label}
                                            className={`px-3 py-3 align-middle first:pl-5 last:pr-5 ${column.numeric ? "text-right tabular-nums" : ""} ${
                                                index === 0 ? "text-text" : "text-text-secondary"}`}>
                                            {column.render ? column.render(row) : column.value(row)}
                                        </td>
                                    ))}
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
            )}
        </section>
    );
}

const csvScore = (row: { attempts: number; averageScore: number }) => (row.attempts > 0 ? percent(row.averageScore) : "");
const csvPass = (row: { attempts: number; passRatePercent: number }) => (row.attempts > 0 ? percent(row.passRatePercent) : "");

export const COURSE_COLUMNS: Column<CourseReport>[] = [
    { label: "Course", value: (row) => row.name, render: (row) => <span className="font-medium">{row.name}</span> },
    { label: "Status", value: (row) => row.status, render: (row) => <StatusBadge status={row.status} /> },
    { label: "Trainer", value: (row) => row.trainerName },
    { label: "Enrolled", value: (row) => row.enrolments, numeric: true },
    {
        label: "Completed",
        numeric: true,
        value: (row) => (row.enrolments > 0 ? `${row.completed} (${percent(row.completionRatePercent)})` : "0"),
        render: (row) => (
            <>
                {row.completed}
                {row.enrolments > 0 && <span className="ml-1 text-xs text-muted">{percent(row.completionRatePercent)}</span>}
            </>
        ),
    },
    { label: "Avg score", value: csvScore, render: score, numeric: true },
    { label: "Pass rate", value: csvPass, render: passRate, numeric: true },
];

export const LEARNER_COLUMNS: Column<LearnerReport>[] = [
    {
        label: "Learner",
        value: (row) => `${row.firstName} ${row.lastName}`,
        render: (row) => (
            <>
                <span className="block font-medium">{row.firstName} {row.lastName}</span>
                <span className="block text-xs text-muted">{row.email}</span>
            </>
        ),
    },
    { label: "Email", value: (row) => row.email, csvOnly: true },
    { label: "Enrolled", value: (row) => row.enrolments, numeric: true },
    { label: "Completed", value: (row) => row.completed, numeric: true },
    { label: "Attempts", value: (row) => row.attempts, numeric: true },
    { label: "Avg score", value: csvScore, render: score, numeric: true },
    { label: "Pass rate", value: csvPass, render: passRate, numeric: true },
];

export function CourseReports({ courses }: { courses: CourseReport[] }) {
    return (
        <ReportTable title="Course report" description="Enrolments and quiz results per course." empty="No active courses yet."
            fileName="course-report.csv" columns={COURSE_COLUMNS} rows={courses} rowKey={(row) => row.courseId} lowPass={isLow} />
    );
}

export function LearnerReports({ learners }: { learners: LearnerReport[] }) {
    return (
        <ReportTable title="Learner report" description="Progress and quiz results per learner." empty="No active learners yet."
            fileName="learner-report.csv" columns={LEARNER_COLUMNS} rows={learners} rowKey={(row) => row.userId} lowPass={isLow} />
    );
}
