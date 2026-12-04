import api from "@/services/api";
import { MOCK_AT_RISK, MOCK_REPORT_SUMMARY } from "@/services/mocks/reports.mock";
import { addMockNotification, isMockMode } from "@/services/notification-service";
import type { AtRiskLearner, BroadcastRequest, BroadcastResponse, ReportSummary } from "@/types/report";

const ADMIN_BASE = "/api/v1/admin";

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
        return MOCK_AT_RISK.map((learner) => ({ ...learner }));
    }
    const response = await api.get<AtRiskLearner[]>(`${ADMIN_BASE}/reports/at-risk`);
    return response.data;
}

export async function broadcast(request: BroadcastRequest): Promise<BroadcastResponse> {
    if (isMockMode()) {
        await delay(200);
        const roles = MOCK_REPORT_SUMMARY.usersByRole;
        const sent = request.userIds?.length
            ?? (request.audience === "ALL" ? MOCK_REPORT_SUMMARY.totalUsers : roles[request.audience ?? "LEARNER"]);
        // Demo learner sees learner announcements
        if (request.audience === "ALL" || request.audience === "LEARNER") {
            addMockNotification({
                notificationId: Date.now(),
                recipientId: -1,
                title: request.title,
                message: request.message,
                notificationType: "SYSTEM",
                priority: request.priority,
                isRead: false,
                readAt: null,
                createdAt: new Date().toISOString(),
            });
        }
        return { sent };
    }
    const response = await api.post<BroadcastResponse>(`${ADMIN_BASE}/notifications/broadcast`, request);
    return response.data;
}
