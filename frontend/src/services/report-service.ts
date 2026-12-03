import api from "@/services/api";
import { MOCK_REPORT_SUMMARY } from "@/services/mocks/reports.mock";
import { isMockMode } from "@/services/notification-service";
import type { ReportSummary } from "@/types/report";

export async function getReportSummary(): Promise<ReportSummary> {
    if (isMockMode()) {
        await new Promise((resolve) => setTimeout(resolve, 300));
        return { ...MOCK_REPORT_SUMMARY, generatedAt: new Date().toISOString() };
    }
    const response = await api.get<ReportSummary>("/api/v1/admin/reports/summary");
    return response.data;
}