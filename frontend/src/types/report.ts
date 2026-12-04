import type { Priority } from "@/types/notification";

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

export type Audience = "ALL" | "ADMIN" | "TRAINER" | "LEARNER";

// Audience or specific user ids
export interface BroadcastRequest {
    audience?: Audience;
    userIds?: number[];
    priority: Priority;
    title: string;
    message: string;
}

export interface BroadcastResponse {
    sent: number;
}

// Learner whose latest attempt failed
export interface AtRiskLearner {
    userId: number;
    firstName: string;
    lastName: string;
    assessmentId: number;
    assessmentTitle: string;
    lastScore: number;
    passingScore: number;
    attemptsUsed: number;
    maxAttempts: number;
    attemptsLeft: number;
}
