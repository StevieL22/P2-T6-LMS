"use client";

import type { CourseReport, LearnerReport } from "@/types/report";

interface Column<T> {
    label: string;
    value: (row: T) => string | number;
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

const percent = (value: number) => `${value}%`;

// Shared table with CSV export
function ReportTable<T>({ title, empty, fileName, columns, rows, rowKey, lowPass }: {
    title: string;
    empty: string;
    fileName: string;
    columns: Column<T>[];
    rows: T[];
    rowKey: (row: T) => number;
    lowPass: (row: T) => boolean;
}) {
    return (
        <section aria-label={title} className="rounded-lg border border-gray-200 bg-white p-4">
            <div className="flex items-center justify-between">
                <h2 className="text-sm font-semibold text-gray-900">{title}</h2>
                <button
                    type="button"
                    onClick={() => downloadCsv(fileName, toCsv(columns, rows))}
                    disabled={rows.length === 0}
                    className="rounded-md border border-gray-300 px-2 py-1 text-xs font-medium text-gray-700 hover:bg-gray-50 disabled:text-gray-400"
                >
                    Export CSV
                </button>
            </div>
            {rows.length === 0 ? (
                <p className="mt-2 text-sm text-gray-500">{empty}</p>
            ) : (
                <div className="mt-2 overflow-x-auto">
                    <table className="w-full text-sm">
                        <thead>
                            <tr className="text-left text-xs text-gray-500">
                                {columns.map((column) => <th key={column.label} className="py-2 pr-3 font-medium">{column.label}</th>)}
                            </tr>
                        </thead>
                        <tbody>
                            {rows.map((row) => (
                                <tr key={rowKey(row)} data-testid="report-row" data-low={lowPass(row)} className="border-t border-gray-100">
                                    {columns.map((column, index) => (
                                        <td key={column.label} className={`py-2 pr-3 ${index === 0 ? "text-gray-900" : "text-gray-700"} ${
                                            column.label === "Pass rate" && lowPass(row) ? "font-medium text-red-700" : ""}`}>
                                            {column.value(row)}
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

// Flag pass rates below sixty
const isLow = (row: { attempts: number; passRatePercent: number }) => row.attempts > 0 && row.passRatePercent < 60;

export const COURSE_COLUMNS: Column<CourseReport>[] = [
    { label: "Course", value: (row) => row.name },
    { label: "Status", value: (row) => row.status },
    { label: "Trainer", value: (row) => row.trainerName },
    { label: "Enrolled", value: (row) => row.enrolments },
    { label: "Completed", value: (row) => `${row.completed} (${percent(row.completionRatePercent)})` },
    { label: "Avg score", value: (row) => percent(row.averageScore) },
    { label: "Pass rate", value: (row) => percent(row.passRatePercent) },
];

export const LEARNER_COLUMNS: Column<LearnerReport>[] = [
    { label: "Learner", value: (row) => `${row.firstName} ${row.lastName}` },
    { label: "Email", value: (row) => row.email },
    { label: "Enrolled", value: (row) => row.enrolments },
    { label: "Completed", value: (row) => row.completed },
    { label: "Attempts", value: (row) => row.attempts },
    { label: "Avg score", value: (row) => percent(row.averageScore) },
    { label: "Pass rate", value: (row) => percent(row.passRatePercent) },
];

export function CourseReports({ courses }: { courses: CourseReport[] }) {
    return (
        <ReportTable title="Course report" empty="No active courses yet." fileName="course-report.csv"
            columns={COURSE_COLUMNS} rows={courses} rowKey={(row) => row.courseId} lowPass={isLow} />
    );
}

export function LearnerReports({ learners }: { learners: LearnerReport[] }) {
    return (
        <ReportTable title="Learner report" empty="No active learners yet." fileName="learner-report.csv"
            columns={LEARNER_COLUMNS} rows={learners} rowKey={(row) => row.userId} lowPass={isLow} />
    );
}
