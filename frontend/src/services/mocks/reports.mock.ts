import type { AtRiskLearner, ReportSummary } from "@/types/report";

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

// Lowest scores first like the backend
export const MOCK_AT_RISK: AtRiskLearner[] = [
    { userId: 21, firstName: "Ben", lastName: "Ng", assessmentId: 4, assessmentTitle: "SQL Final Quiz", lastScore: 30, passingScore: 70, attemptsUsed: 2, maxAttempts: 3, attemptsLeft: 1 },
    { userId: 17, firstName: "Ada", lastName: "Lovelace", assessmentId: 2, assessmentTitle: "Java Module 2 Quiz", lastScore: 45, passingScore: 70, attemptsUsed: 1, maxAttempts: 3, attemptsLeft: 2 },
    { userId: 33, firstName: "Sam", lastName: "Patel", assessmentId: 6, assessmentTitle: "React Basics Quiz", lastScore: 55, passingScore: 60, attemptsUsed: 3, maxAttempts: 3, attemptsLeft: 0 },
    { userId: 9, firstName: "Mia", lastName: "Chen", assessmentId: 4, assessmentTitle: "SQL Final Quiz", lastScore: 65, passingScore: 70, attemptsUsed: 1, maxAttempts: 3, attemptsLeft: 2 },
];
