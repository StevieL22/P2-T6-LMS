import api from "@/services/api";
import { MOCK_AT_RISK, MOCK_AUDIT, MOCK_COURSE_REPORTS, MOCK_LEARNER_REPORTS, MOCK_REPORT_SUMMARY } from "@/services/mocks/reports.mock";
import { addMockNotification, isMockMode, type MockRole } from "@/services/notification-service";
import type { AtRiskLearner, AuditEntry, BroadcastRequest, BroadcastResponse, CourseReport, LearnerReport, ReportSummary } from "@/types/report";

const ADMIN_BASE = "/api/v1/admin";

let mockAudit = MOCK_AUDIT.map((entry) => ({ ...entry }));
let mockAtRisk = MOCK_AT_RISK.map((learner) => ({ ...learner }));

// Fresh mock copies for tests
export function resetMockReports() {
    mockAudit = MOCK_AUDIT.map((entry) => ({ ...entry }));
    mockAtRisk = MOCK_AT_RISK.map((learner) => ({ ...learner }));
}

function delay(ms = 300): Promise<void> {
    return new Promise((resolve) => setTimeout(resolve, ms));
}

export async function getReportSummary(): Promise<ReportSummary> {
    if (isMockMode()) {
        await delay();
        return { ...MOCK_REPORT_SUMMARY, generatedAt: new Date().toISOString() };
    }
    const response = await api.get<ReportSummary>(`${ADMIN_BASE}/reports/summary`);
    return response.data;
}

export async function getAtRiskLearners(): Promise<AtRiskLearner[]> {
    if (isMockMode()) {
        await delay();
        return mockAtRisk.map((learner) => ({ ...learner }));
    }
    const response = await api.get<AtRiskLearner[]>(`${ADMIN_BASE}/reports/at-risk`);
    return response.data;
}

export async function getCourseReports(): Promise<CourseReport[]> {
    if (isMockMode()) {
        await delay();
        return MOCK_COURSE_REPORTS.map((course) => ({ ...course }));
    }
    const response = await api.get<CourseReport[]>(`${ADMIN_BASE}/reports/courses`);
    return response.data;
}

export async function getLearnerReports(): Promise<LearnerReport[]> {
    if (isMockMode()) {
        await delay();
        return MOCK_LEARNER_REPORTS.map((learner) => ({ ...learner }));
    }
    const response = await api.get<LearnerReport[]>(`${ADMIN_BASE}/reports/learners`);
    return response.data;
}

export async function getAuditLog(limit = 10): Promise<AuditEntry[]> {
    if (isMockMode()) {
        await delay();
        return mockAudit.slice(0, limit).map((entry) => ({ ...entry }));
    }
    const response = await api.get<AuditEntry[]>(`${ADMIN_BASE}/audit`, { params: { limit } });
    return response.data;
}

export async function broadcast(request: BroadcastRequest): Promise<BroadcastResponse> {
    if (isMockMode()) {
        await delay(200);
        const byRole = MOCK_REPORT_SUMMARY.usersByRole;
        const sent = request.userIds?.length
            ?? (request.audience === "ALL" ? MOCK_REPORT_SUMMARY.totalUsers : byRole[request.audience ?? "LEARNER"]);
        // Each role inbox gets copy
        const inboxes: MockRole[] = request.userIds?.length || !request.audience ? ["LEARNER"]
            : request.audience === "ALL" ? ["ADMIN", "TRAINER", "LEARNER"] : [request.audience];
        const now = new Date().toISOString();
        addMockNotification({
            notificationId: Date.now(),
            recipientId: -1,
            title: request.title,
            message: request.message,
            notificationType: "SYSTEM",
            priority: request.priority,
            isRead: false,
            readAt: null,
            createdAt: now,
        }, inboxes);
        // One learner counts as Notify
        const notified = request.userIds?.length === 1 ? MOCK_LEARNER_REPORTS.find((l) => l.userId === request.userIds?.[0]) : undefined;
        mockAtRisk = mockAtRisk.map((l) => (l.userId === notified?.userId && request.message.includes(`on ${l.assessmentTitle}.`)
            ? { ...l, notifiedAt: now } : l));
        const target = notified ? `${notified.firstName} ${notified.lastName}` : `${sent} user${sent === 1 ? "" : "s"}`;
        mockAudit.unshift({
            auditId: Date.now(),
            adminId: 9001,
            adminName: "Ada Admin",
            action: notified ? "NOTIFY" : "BROADCAST",
            detail: `${request.priority} priority to ${target}: ${request.title}`,
            createdAt: now,
        });
        return { sent };
    }
    const response = await api.post<BroadcastResponse>(`${ADMIN_BASE}/notifications/broadcast`, request);
    return response.data;
}
