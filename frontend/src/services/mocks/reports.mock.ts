import type { AtRiskLearner, AuditEntry, CourseReport, LearnerReport, ReportSummary } from "@/types/report";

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

// Sorted by name like the backend
export const MOCK_COURSE_REPORTS: CourseReport[] = [
    { courseId: 2, name: "Java Fundamentals", status: "PUBLISHED", trainerName: "Tia Ray", enrolments: 28, completed: 12, completionRatePercent: 42.9, attempts: 41, averageScore: 74.2, passRatePercent: 78 },
    { courseId: 5, name: "React Basics", status: "PUBLISHED", trainerName: "Omar Diaz", enrolments: 22, completed: 6, completionRatePercent: 27.3, attempts: 30, averageScore: 68.5, passRatePercent: 63.3 },
    { courseId: 4, name: "SQL Essentials", status: "PUBLISHED", trainerName: "Tia Ray", enrolments: 31, completed: 13, completionRatePercent: 41.9, attempts: 52, averageScore: 71.8, passRatePercent: 71.2 },
    { courseId: 7, name: "TypeScript Deep Dive", status: "DRAFT", trainerName: "Omar Diaz", enrolments: 0, completed: 0, completionRatePercent: 0, attempts: 0, averageScore: 0, passRatePercent: 0 },
];

// Sorted by last name
export const MOCK_LEARNER_REPORTS: LearnerReport[] = [
    { userId: 9, firstName: "Mia", lastName: "Chen", email: "mia.chen@lms.dev", enrolments: 3, completed: 2, attempts: 5, averageScore: 81.4, passRatePercent: 80 },
    { userId: 17, firstName: "Ada", lastName: "Lovelace", email: "ada@lms.dev", enrolments: 2, completed: 1, attempts: 3, averageScore: 66.7, passRatePercent: 66.7 },
    { userId: 21, firstName: "Ben", lastName: "Ng", email: "ben.ng@lms.dev", enrolments: 2, completed: 0, attempts: 3, averageScore: 41.7, passRatePercent: 0 },
    { userId: 33, firstName: "Sam", lastName: "Patel", email: "sam.patel@lms.dev", enrolments: 1, completed: 0, attempts: 3, averageScore: 50, passRatePercent: 0 },
];

// Newest first like the backend
export const MOCK_AUDIT: AuditEntry[] = [
    { auditId: 2, adminId: 1, adminName: "Demo Admin", action: "BROADCAST", detail: "HIGH priority to 1 users: Your quiz needs attention", createdAt: "2026-12-03T18:20:00Z" },
    { auditId: 1, adminId: 1, adminName: "Demo Admin", action: "BROADCAST", detail: "MEDIUM priority to 32 users: Welcome to Sprint 2", createdAt: "2026-12-02T14:05:00Z" },
];
