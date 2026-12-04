import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import AdminReportsPage from "@/app/(protected)/admin/reports/page";
import { AtRiskLearners, BroadcastForm } from "@/components/reports/AdminTools";
import ReportsSummary from "@/components/reports/ReportsSummary";
import api from "@/services/api";
import { MOCK_AT_RISK, MOCK_REPORT_SUMMARY } from "@/services/mocks/reports.mock";
import { getTopNotifications, resetMockNotifications } from "@/services/notification-service";
import { broadcast, getAtRiskLearners, getReportSummary } from "@/services/report-service";

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn() },
}));

const mockedGet = (api as unknown as { get: jest.Mock }).get;
const mockedPost = (api as unknown as { post: jest.Mock }).post;

beforeEach(() => {
    process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    resetMockNotifications();
    jest.clearAllMocks();
});

describe("report service", () => {
    test("returns the mock summary in mock mode", async () => {
        const summary = await getReportSummary();

        expect(summary.totalUsers).toBe(40);
        expect(mockedGet).not.toHaveBeenCalled();
    });

    test("broadcast in mock mode reaches the demo learner", async () => {
        const result = await broadcast({ audience: "LEARNER", priority: "HIGH", title: "Exam moved", message: "Now Friday" });

        expect(result.sent).toBe(32);
        const [first] = await getTopNotifications(1);
        expect(first.title).toBe("Exam moved");
        expect(first.priority).toBe("HIGH");
        expect((await broadcast({ userIds: [21], priority: "LOW", title: "Hi", message: "Hey" })).sent).toBe(1);
    });

    test("calls the admin endpoints otherwise", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedGet.mockResolvedValueOnce({ data: MOCK_AT_RISK });
        mockedPost.mockResolvedValueOnce({ data: { sent: 2 } });
        const request = { audience: "TRAINER" as const, priority: "MEDIUM" as const, title: "Hi", message: "Hey" };

        expect(await getAtRiskLearners()).toHaveLength(4);
        expect(await broadcast(request)).toEqual({ sent: 2 });
        expect(mockedGet).toHaveBeenCalledWith("/api/v1/admin/reports/at-risk");
        expect(mockedPost).toHaveBeenCalledWith("/api/v1/admin/notifications/broadcast", request);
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
        let fail = true;
        mockedGet.mockImplementation(async (url: string) => {
            if (url.endsWith("at-risk")) return { data: MOCK_AT_RISK };
            if (fail) {
                fail = false;
                throw new Error("down");
            }
            return { data: MOCK_REPORT_SUMMARY };
        });

        render(<AdminReportsPage />);
        expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load the report");

        await userEvent.click(screen.getByRole("button", { name: "Retry" }));
        expect(await screen.findAllByTestId("stat-card")).toHaveLength(6);
    });
});

describe("admin tools", () => {
    test("broadcast form needs a title and message", async () => {
        render(<BroadcastForm />);

        await userEvent.click(screen.getByRole("button", { name: "Send" }));

        expect(screen.getByRole("alert")).toHaveTextContent("Title and message are required.");
    });

    test("broadcast form sends and confirms", async () => {
        render(<BroadcastForm />);
        await userEvent.selectOptions(screen.getByLabelText("Priority"), "HIGH");
        await userEvent.type(screen.getByLabelText("Title"), "Exam moved");
        await userEvent.type(screen.getByLabelText("Message"), "Now on Friday");

        await userEvent.click(screen.getByRole("button", { name: "Send" }));

        expect(await screen.findByRole("status")).toHaveTextContent("Sent to 32 users.");
        expect(screen.getByRole("link", { name: "Open notifications" })).toHaveAttribute("href", "/notifications");
    });

    test("broadcast form shows a send failure", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedPost.mockRejectedValueOnce(new Error("down"));
        render(<BroadcastForm />);
        await userEvent.type(screen.getByLabelText("Title"), "Hi");
        await userEvent.type(screen.getByLabelText("Message"), "Hey");

        await userEvent.click(screen.getByRole("button", { name: "Send" }));

        expect(await screen.findByRole("alert")).toHaveTextContent("Could not send");
    });

    test("at risk table nudges one learner", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedPost.mockResolvedValueOnce({ data: { sent: 1 } });
        render(<AtRiskLearners learners={MOCK_AT_RISK} />);

        const [first] = screen.getAllByTestId("at-risk-row");
        expect(first).toHaveTextContent("Ben Ng");
        await userEvent.click(within(first).getByRole("button", { name: "Notify" }));

        expect(await within(first).findByRole("button", { name: "Notified" })).toBeDisabled();
        expect(mockedPost).toHaveBeenCalledWith("/api/v1/admin/notifications/broadcast", {
            userIds: [21],
            priority: "HIGH",
            title: "Your quiz needs attention",
            message: "You scored 30% on SQL Final Quiz. 1 attempts left.",
        });
    });

    test("at risk table offers retry on failure", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedPost.mockRejectedValueOnce(new Error("down"));
        render(<AtRiskLearners learners={MOCK_AT_RISK.slice(1, 2)} />);

        await userEvent.click(screen.getByRole("button", { name: "Notify" }));

        expect(await screen.findByRole("button", { name: "Retry" })).toBeEnabled();
    });

    test("at risk table handles nobody failing", () => {
        render(<AtRiskLearners learners={[]} />);

        expect(screen.getByText("No learners are failing right now.")).toBeInTheDocument();
    });

    test("reports page shows at risk learners and the form", async () => {
        render(<AdminReportsPage />);

        expect(await screen.findAllByTestId("at-risk-row")).toHaveLength(4);
        expect(screen.getByRole("region", { name: "Send announcement" })).toBeInTheDocument();
    });
});
