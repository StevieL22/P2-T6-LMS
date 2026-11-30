import type { ReportSummary } from "@/types/report";

export const MOCK_REPORT_SUMMARY: ReportSummary = {
    totalUsers: 40,
    usersByRole: {
        ADMIN: 2,
        TRAINER: 6,
        LEARNER: 32 },
    totalCourses: 12,
    publishedCourses: 9,
    totalEnrolments: 95,
    activeEnrolments: 64,
    completedEnrolments: 31,
    completionRatePercent: 32.6,
    assessmentAttempts: 140,
    passRatePercent: 71.4,
    generatedAt: new Date().toISOString(),
};