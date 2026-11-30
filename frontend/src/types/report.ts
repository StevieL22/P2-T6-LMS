export interface UsersByRole {
    ADMIN: number;
    TRAINER: number;
    LEARNER: number;
}

export interface ReportSummary {
    totalUsers: number;
    usersByRole: UsersByRole;
    totalCourses: number;
    publishedCourses: number;
    totalEnrolments: number;
    activeEnrolments: number;
    completedEnrolments: number;
    completionRatePercent: number;
    assessmentAttempts: number;
    passRatePercent: number;
    generatedAt: string;
}
