import type { AtRiskLearner, AuditEntry, CourseReport, LearnerReport, ReportSummary } from "@/types/report";

// Matches the M5 demo seed
export const MOCK_REPORT_SUMMARY: ReportSummary = {
    totalUsers: 9,
    usersByRole: {
        ADMIN: 1,
        TRAINER: 2,
        LEARNER: 6 },
    totalCourses: 4,
    publishedCourses: 3,
    totalEnrolments: 13,
    activeEnrolments: 7,
    completedEnrolments: 6,
    completionRatePercent: 46.2,
    assessmentAttempts: 16,
    passRatePercent: 56.3,
    generatedAt: new Date().toISOString(),
};

// Lowest scores first like the backend
export const MOCK_AT_RISK: AtRiskLearner[] = [
    { userId: 9008, firstName: "Ben", lastName: "Ng", assessmentId: 9301, assessmentTitle: "Module 1 Quiz", lastScore: 45, passingScore: 70, attemptsUsed: 2, maxAttempts: 3, attemptsLeft: 1 },
    { userId: 9004, firstName: "Leo", lastName: "Learner", assessmentId: 9303, assessmentTitle: "Spring Boot APIs Quiz", lastScore: 55, passingScore: 70, attemptsUsed: 1, maxAttempts: 3, attemptsLeft: 2 },
    { userId: 9007, firstName: "Priya", lastName: "Shah", assessmentId: 9304, assessmentTitle: "React Basics Quiz", lastScore: 58, passingScore: 60, attemptsUsed: 3, maxAttempts: 3, attemptsLeft: 0 },
    { userId: 9009, firstName: "Sara", lastName: "Kim", assessmentId: 9303, assessmentTitle: "Spring Boot APIs Quiz", lastScore: 68, passingScore: 70, attemptsUsed: 2, maxAttempts: 3, attemptsLeft: 1 },
];

// Sorted by name like the backend
export const MOCK_COURSE_REPORTS: CourseReport[] = [
    { courseId: 9101, name: "Java Fundamentals", status: "AVAILABLE", trainerName: "Tara Trainer", enrolments: 5, completed: 3, completionRatePercent: 60, attempts: 8, averageScore: 69.3, passRatePercent: 62.5 },
    { courseId: 9104, name: "React Advanced", status: "DRAFT", trainerName: "Omar Okafor", enrolments: 0, completed: 0, completionRatePercent: 0, attempts: 0, averageScore: 0, passRatePercent: 0 },
    { courseId: 9103, name: "React Basics", status: "AVAILABLE", trainerName: "Omar Okafor", enrolments: 4, completed: 2, completionRatePercent: 50, attempts: 4, averageScore: 75.8, passRatePercent: 75 },
    { courseId: 9102, name: "Spring Boot APIs", status: "AVAILABLE", trainerName: "Tara Trainer", enrolments: 4, completed: 1, completionRatePercent: 25, attempts: 4, averageScore: 63.8, passRatePercent: 25 },
];

// Sorted by last name
export const MOCK_LEARNER_REPORTS: LearnerReport[] = [
    { userId: 9009, firstName: "Sara", lastName: "Kim", email: "sara.kim@team6.demo", enrolments: 2, completed: 0, attempts: 2, averageScore: 71.5, passRatePercent: 50 },
    { userId: 9004, firstName: "Leo", lastName: "Learner", email: "leo.learner@m5.demo", enrolments: 3, completed: 2, attempts: 4, averageScore: 73, passRatePercent: 75 },
    { userId: 9005, firstName: "Mia", lastName: "Moreno", email: "mia.learner@m5.demo", enrolments: 2, completed: 2, attempts: 3, averageScore: 90, passRatePercent: 100 },
    { userId: 9008, firstName: "Ben", lastName: "Ng", email: "ben.ng@team6.demo", enrolments: 2, completed: 0, attempts: 3, averageScore: 41.7, passRatePercent: 0 },
    { userId: 9006, firstName: "Noah", lastName: "Nguyen", email: "noah.learner@m5.demo", enrolments: 2, completed: 2, attempts: 2, averageScore: 80, passRatePercent: 100 },
    { userId: 9007, firstName: "Priya", lastName: "Shah", email: "priya.shah@team6.demo", enrolments: 2, completed: 0, attempts: 2, averageScore: 61, passRatePercent: 0 },
];

// Newest first like the backend
export const MOCK_AUDIT: AuditEntry[] = [
    { auditId: 2, adminId: 9001, adminName: "Ada Admin", action: "BROADCAST", detail: "HIGH priority to 1 user: Your quiz needs attention", createdAt: "2026-12-03T18:20:00Z" },
    { auditId: 1, adminId: 9001, adminName: "Ada Admin", action: "BROADCAST", detail: "MEDIUM priority to 6 users: Welcome to Sprint 2", createdAt: "2026-12-02T14:05:00Z" },
];
