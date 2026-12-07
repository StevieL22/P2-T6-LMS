import type { AtRiskLearner, AuditEntry, CourseReport, LearnerReport, ReportSummary } from "@/types/report";

// Matches the M5 demo seed
export const MOCK_REPORT_SUMMARY: ReportSummary = {
    totalUsers: 8,
    usersByRole: {
        ADMIN: 1,
        TRAINER: 2,
        LEARNER: 5 },
    totalCourses: 4,
    publishedCourses: 3,
    totalEnrolments: 10,
    activeEnrolments: 3,
    completedEnrolments: 7,
    completionRatePercent: 70,
    assessmentAttempts: 15,
    passRatePercent: 60,
    generatedAt: new Date().toISOString(),
};

// Lowest scores first
export const MOCK_AT_RISK: AtRiskLearner[] = [
    { userId: 9007, firstName: "Pia", lastName: "Patel", assessmentId: 9501, assessmentTitle: "Module 1 Quiz", lastScore: 45, passingScore: 70, attemptsUsed: 2, maxAttempts: 3, attemptsLeft: 1, notifiedAt: null },
    { userId: 9004, firstName: "Leo", lastName: "Learner", assessmentId: 9503, assessmentTitle: "Spring Boot APIs Quiz", lastScore: 55, passingScore: 70, attemptsUsed: 1, maxAttempts: 3, attemptsLeft: 2, notifiedAt: null },
    { userId: 9008, firstName: "Raj", lastName: "Rao", assessmentId: 9504, assessmentTitle: "React Basics Quiz", lastScore: 58, passingScore: 60, attemptsUsed: 3, maxAttempts: 3, attemptsLeft: 0, notifiedAt: "2026-12-05T18:20:00Z" },
];

// Sorted by name
export const MOCK_COURSE_REPORTS: CourseReport[] = [
    { courseId: 9101, name: "Java Fundamentals", status: "AVAILABLE", trainerName: "Tara Trainer", enrolments: 5, completed: 4, completionRatePercent: 80, attempts: 8, averageScore: 70.5, passRatePercent: 75 },
    { courseId: 9104, name: "React Advanced", status: "DRAFT", trainerName: "Omar Okafor", enrolments: 0, completed: 0, completionRatePercent: 0, attempts: 0, averageScore: 0, passRatePercent: 0 },
    { courseId: 9103, name: "React Basics", status: "AVAILABLE", trainerName: "Omar Okafor", enrolments: 3, completed: 2, completionRatePercent: 66.7, attempts: 5, averageScore: 66, passRatePercent: 40 },
    { courseId: 9102, name: "Spring Boot APIs", status: "AVAILABLE", trainerName: "Tara Trainer", enrolments: 2, completed: 1, completionRatePercent: 50, attempts: 2, averageScore: 68.5, passRatePercent: 50 },
];

// Sorted by last name
export const MOCK_LEARNER_REPORTS: LearnerReport[] = [
    { userId: 9004, firstName: "Leo", lastName: "Learner", email: "leo.learner@m5.demo", enrolments: 3, completed: 2, attempts: 4, averageScore: 73, passRatePercent: 75 },
    { userId: 9005, firstName: "Mia", lastName: "Moreno", email: "mia.learner@m5.demo", enrolments: 2, completed: 2, attempts: 3, averageScore: 90, passRatePercent: 100 },
    { userId: 9006, firstName: "Noah", lastName: "Nguyen", email: "noah.learner@m5.demo", enrolments: 2, completed: 2, attempts: 2, averageScore: 80, passRatePercent: 100 },
    { userId: 9007, firstName: "Pia", lastName: "Patel", email: "pia.learner@m5.demo", enrolments: 1, completed: 0, attempts: 2, averageScore: 37.5, passRatePercent: 0 },
    { userId: 9008, firstName: "Raj", lastName: "Rao", email: "raj.learner@m5.demo", enrolments: 2, completed: 1, attempts: 4, averageScore: 58.5, passRatePercent: 25 },
];

// Newest first like the backend
export const MOCK_AUDIT: AuditEntry[] = [
    { auditId: 9802, adminId: 9001, adminName: "Ada Admin", action: "NOTIFY", detail: "HIGH priority to Raj Rao: Your quiz needs attention", createdAt: "2026-12-05T18:20:00Z" },
    { auditId: 9801, adminId: 9001, adminName: "Ada Admin", action: "BROADCAST", detail: "MEDIUM priority to 5 users: Welcome to Sprint 2", createdAt: "2026-12-03T14:05:00Z" },
];
