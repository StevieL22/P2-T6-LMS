import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import AdminReportsPage from "@/app/(protected)/admin/reports/page";
import ReportsSummary from "@/components/reports/ReportsSummary";
import api from "@/services/api";
import { MOCK_REPORT_SUMMARY } from "@/services/mocks/reports.mock";
import { getReportSummary } from "@/services/report-service";

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn() },
}));

const mockedGet = (api as unknown as { get: jest.Mock }).get;

beforeEach(() => {
    process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    jest.clearAllMocks();
});

describe("report service", () => {
    test("returns the mock summary in mock mode", async () => {
        const summary = await getReportSummary();

        expect(summary.totalUsers).toBe(40);
        expect(mockedGet).not.toHaveBeenCalled();
    });

    test("calls the admin summary endpoint otherwise", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedGet.mockResolvedValueOnce({ data: MOCK_REPORT_SUMMARY });

        await getReportSummary();

        expect(mockedGet).toHaveBeenCalledWith("/api/v1/admin/reports/summary");
    });
});

describe("ReportsSummary", () => {
    test("shows every KPI card and the role breakdown", () => {
        render(<ReportsSummary summary={MOCK_REPORT_SUMMARY} />);

        expect(screen.getAllByTestId("stat-card")).toHaveLength(6);
        expect(screen.getByText("32.6%")).toBeInTheDocument();
        expect(screen.getByText("64 active, 31 completed")).toBeInTheDocument();

        const roles = screen.getByRole("region", { name: "Users by role" });
        expect(within(roles).getByText("Learner").nextSibling).toHaveTextContent("32");
    });
});

describe("Admin reports page", () => {
    test("loads the summary", async () => {
        render(<AdminReportsPage />);

        expect(screen.getByText("Loading report...")).toBeInTheDocument();
        expect(await screen.findAllByTestId("stat-card")).toHaveLength(6);
    });

    test("shows an error and recovers on Retry", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedGet.mockRejectedValueOnce(new Error("down"));
        mockedGet.mockResolvedValueOnce({ data: MOCK_REPORT_SUMMARY });

        render(<AdminReportsPage />);
        expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load the report");

        await userEvent.click(screen.getByRole("button", { name: "Retry" }));
        expect(await screen.findAllByTestId("stat-card")).toHaveLength(6);
    });
});
