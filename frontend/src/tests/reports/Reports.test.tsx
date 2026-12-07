import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import AdminReportsPage from "@/app/(protected)/admin/reports/page";
import NotificationBell from "@/components/notifications/NotificationBell";
import { NotificationsProvider } from "@/contexts/NotificationsContext";
import { AtRiskLearners, AuditLog, BroadcastForm } from "@/components/reports/AdminTools";
import { COURSE_COLUMNS, CourseReports, LearnerReports, toCsv } from "@/components/reports/ReportTables";
import ReportsSummary from "@/components/reports/ReportsSummary";
import api from "@/services/api";
import { MOCK_AT_RISK, MOCK_AUDIT, MOCK_COURSE_REPORTS, MOCK_LEARNER_REPORTS, MOCK_REPORT_SUMMARY } from "@/services/mocks/reports.mock";
import { getTopNotifications, resetMockNotifications } from "@/services/notification-service";
import { broadcast, getAtRiskLearners, getAuditLog, getCourseReports, getLearnerReports, getReportSummary, resetMockReports } from "@/services/report-service";

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn() },
}));

const mockedGet = (api as unknown as { get: jest.Mock }).get;
const mockedPost = (api as unknown as { post: jest.Mock }).post;

beforeEach(() => {
    process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    resetMockNotifications();
    resetMockReports();
    jest.clearAllMocks();
});

describe("report service", () => {
    test("returns the mock summary in mock mode", async () => {
        const summary = await getReportSummary();

        expect(summary.totalUsers).toBe(8);
        expect(mockedGet).not.toHaveBeenCalled();
    });

    test("broadcast in mock mode reaches the demo learner", async () => {
        const result = await broadcast({ audience: "LEARNER", priority: "HIGH", title: "Exam moved", message: "Now Friday" });

        expect(result.sent).toBe(5);
        const [first] = await getTopNotifications(1);
        expect(first.title).toBe("Exam moved");
        expect(first.priority).toBe("HIGH");
        expect((await broadcast({ userIds: [9008], priority: "LOW", title: "Hi", message: "Hey" })).sent).toBe(1);
    });

    test("calls the admin endpoints otherwise", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedGet.mockResolvedValueOnce({ data: MOCK_AT_RISK });
        mockedPost.mockResolvedValueOnce({ data: { sent: 2 } });
        const request = { audience: "TRAINER" as const, priority: "MEDIUM" as const, title: "Hi", message: "Hey" };

        expect(await getAtRiskLearners()).toHaveLength(3);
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
        expect(screen.getByText("70.0%")).toBeInTheDocument();
        expect(screen.getByText("3 active, 7 completed")).toBeInTheDocument();

        const roles = screen.getByRole("region", { name: "Users by role" });
        expect(within(roles).getByText("Learner").nextSibling).toHaveTextContent("5");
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
            if (url.endsWith("courses")) return { data: MOCK_COURSE_REPORTS };
            if (url.endsWith("learners")) return { data: MOCK_LEARNER_REPORTS };
            if (url.endsWith("audit")) return { data: MOCK_AUDIT };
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

        expect(await screen.findByRole("status")).toHaveTextContent("Sent to 5 users.");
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

    test("at risk table notifies one learner", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedPost.mockResolvedValueOnce({ data: { sent: 1 } });
        render(<AtRiskLearners learners={MOCK_AT_RISK} />);

        const [first] = screen.getAllByTestId("at-risk-row");
        expect(first).toHaveTextContent("Pia Patel");
        await userEvent.click(within(first).getByRole("button", { name: "Notify" }));

        expect(await within(first).findByRole("button", { name: "Notified" })).toBeDisabled();
        expect(mockedPost).toHaveBeenCalledWith("/api/v1/admin/notifications/broadcast", {
            userIds: [9007],
            priority: "HIGH",
            title: "Your quiz needs attention",
            message: "You scored 45% on Module 1 Quiz. 1 attempt left.",
        });
    });

    test("notify wording handles no attempts left", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedPost.mockResolvedValueOnce({ data: { sent: 1 } });
        render(<AtRiskLearners learners={[{ ...MOCK_AT_RISK[2], notifiedAt: null }]} />);

        await userEvent.click(screen.getByRole("button", { name: "Notify" }));

        expect(mockedPost).toHaveBeenCalledWith("/api/v1/admin/notifications/broadcast", expect.objectContaining({
            userIds: [9008],
            priority: "HIGH",
            message: "You scored 58% on React Basics Quiz. No attempts left. Please contact your trainer.",
        }));
    });

    test("at risk table offers retry on failure", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedPost.mockRejectedValueOnce(new Error("down"));
        render(<AtRiskLearners learners={MOCK_AT_RISK.slice(1, 2)} />);

        await userEvent.click(screen.getByRole("button", { name: "Notify" }));

        expect(await screen.findByRole("button", { name: "Retry" })).toBeEnabled();
    });

    test("learners notified since their attempt stay notified", () => {
        render(<AtRiskLearners learners={MOCK_AT_RISK} />);

        const raj = screen.getAllByTestId("at-risk-row")[2];
        expect(within(raj).getByRole("button", { name: "Notified" })).toBeDisabled();
        expect(within(raj).getByText("None left")).toBeInTheDocument();
        expect(within(screen.getAllByTestId("at-risk-row")[0]).getByRole("button", { name: "Notify" })).toBeEnabled();
    });

    test("notify marks only that quiz", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedPost.mockResolvedValueOnce({ data: { sent: 1 } });
        const pia = { ...MOCK_AT_RISK[0], notifiedAt: null };
        render(<AtRiskLearners learners={[pia, { ...pia, assessmentId: 9502, assessmentTitle: "Module 2 Quiz" }]} />);
        const [first, second] = screen.getAllByTestId("at-risk-row");

        await userEvent.click(within(first).getByRole("button", { name: "Notify" }));

        expect(await within(first).findByRole("button", { name: "Notified" })).toBeDisabled();
        expect(within(second).getByRole("button", { name: "Notify" })).toBeEnabled();
    });

    test("unlimited attempts match M4 wording", () => {
        render(<AtRiskLearners learners={[{ ...MOCK_AT_RISK[1], maxAttempts: -1, attemptsLeft: -1 }]} />);
        expect(screen.getByText("Unlimited")).toBeInTheDocument();
    });

    test("at risk table handles nobody failing", () => {
        render(<AtRiskLearners learners={[]} />);

        expect(screen.getByText("No learners are failing right now.")).toBeInTheDocument();
    });

    test("reports page shows at risk learners and the form", async () => {
        render(<AdminReportsPage />);

        expect(await screen.findAllByTestId("at-risk-row")).toHaveLength(3);
        expect(screen.getByRole("region", { name: "Send announcement" })).toBeInTheDocument();
    });
});

describe("course and learner reports", () => {
    test("service calls the report endpoints", async () => {
        expect(await getCourseReports()).toHaveLength(4);
        expect(await getLearnerReports()).toHaveLength(5);
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedGet.mockResolvedValueOnce({ data: MOCK_COURSE_REPORTS }).mockResolvedValueOnce({ data: [] });

        expect(await getCourseReports()).toHaveLength(4);
        expect(await getLearnerReports()).toEqual([]);
        expect(mockedGet).toHaveBeenNthCalledWith(1, "/api/v1/admin/reports/courses");
        expect(mockedGet).toHaveBeenNthCalledWith(2, "/api/v1/admin/reports/learners");
    });

    test("course table flags low pass rates", () => {
        render(<CourseReports courses={MOCK_COURSE_REPORTS} />);

        const rows = screen.getAllByTestId("report-row");
        expect(rows).toHaveLength(4);
        expect(rows[0]).toHaveTextContent("Java Fundamentals");
        expect(rows[0]).toHaveTextContent("Published");
        expect(rows[0]).toHaveTextContent("80.0%");
        expect(rows[1]).toHaveTextContent("Draft");
        expect(within(rows[1]).getAllByLabelText("No data")).toHaveLength(2);
        expect(rows[0]).toHaveAttribute("data-low", "false");
        expect(rows[1]).toHaveAttribute("data-low", "false");
        expect(rows[3]).toHaveAttribute("data-low", "true");
    });

    test("learner table flags low pass rates", () => {
        render(<LearnerReports learners={MOCK_LEARNER_REPORTS} />);

        const pia = screen.getAllByTestId("report-row")[3];
        expect(pia).toHaveTextContent("pia.learner@m5.demo");
        expect(pia).toHaveAttribute("data-low", "true");
    });

    test("empty tables disable export", () => {
        render(<LearnerReports learners={[]} />);

        expect(screen.getByText("No active learners yet.")).toBeInTheDocument();
        expect(screen.getByRole("button", { name: "Export CSV" })).toBeDisabled();
    });

    test("csv escapes commas and quotes", () => {
        const csv = toCsv(COURSE_COLUMNS, [{ ...MOCK_COURSE_REPORTS[0], name: 'Java, "Core"' }]);

        expect(csv.split("\n")[0]).toBe("Course,Status,Trainer,Enrolled,Completed,Avg score,Pass rate");
        expect(csv.split("\n")[1]).toBe('"Java, ""Core""",AVAILABLE,Tara Trainer,5,4 (80.0%),70.5%,75.0%');
    });

    test("export downloads a csv file", async () => {
        const createUrl = jest.fn(() => "blob:report");
        const revokeUrl = jest.fn();
        Object.assign(URL, { createObjectURL: createUrl, revokeObjectURL: revokeUrl });
        const click = jest.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(() => {});
        render(<CourseReports courses={MOCK_COURSE_REPORTS} />);

        await userEvent.click(screen.getByRole("button", { name: "Export CSV" }));

        expect(createUrl).toHaveBeenCalledTimes(1);
        expect(click).toHaveBeenCalledTimes(1);
        expect(revokeUrl).toHaveBeenCalledWith("blob:report");
        click.mockRestore();
    });

    test("reports page shows both tables", async () => {
        render(<AdminReportsPage />);

        expect(await screen.findByRole("region", { name: "Course report" })).toBeInTheDocument();
        expect(screen.getByRole("region", { name: "Learner report" })).toBeInTheDocument();
    });
});

describe("admin audit log", () => {
    test("mock broadcast adds an entry on top", async () => {
        expect(await getAuditLog()).toHaveLength(2);
        await broadcast({ audience: "ALL", priority: "LOW", title: "Hello", message: "Hi all" });

        const [latest] = await getAuditLog(1);
        expect(latest.detail).toBe("LOW priority to 8 users: Hello");
    });

    test("calls the audit endpoint otherwise", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedGet.mockResolvedValueOnce({ data: MOCK_AUDIT });

        expect(await getAuditLog(5)).toHaveLength(2);
        expect(mockedGet).toHaveBeenCalledWith("/api/v1/admin/audit", { params: { limit: 5 } });
    });

    test("lists entries or an empty message", () => {
        const { rerender } = render(<AuditLog entries={MOCK_AUDIT} />);
        const rows = screen.getAllByTestId("audit-row");
        expect(rows[0]).toHaveTextContent("Your quiz needs attention");
        expect(rows[0]).toHaveTextContent("Notify");
        expect(rows[1]).toHaveTextContent("Announcement");

        rerender(<AuditLog entries={[]} />);
        expect(screen.getByText("No admin actions recorded yet.")).toBeInTheDocument();
    });

    test("page refreshes activity after a broadcast", async () => {
        render(<AdminReportsPage />);
        expect(await screen.findAllByTestId("audit-row")).toHaveLength(2);
        await userEvent.type(screen.getByLabelText("Title"), "Exam moved");
        await userEvent.type(screen.getByLabelText("Message"), "Now Friday");

        await userEvent.click(screen.getByRole("button", { name: "Send" }));

        expect(await screen.findByText("MEDIUM priority to 5 users: Exam moved")).toBeInTheDocument();
        expect(screen.getAllByTestId("audit-row")).toHaveLength(3);
    });

    test("notify names the learner in the activity log", async () => {
        render(<AdminReportsPage />);
        const pia = (await screen.findAllByTestId("at-risk-row"))[0];

        await userEvent.click(within(pia).getByRole("button", { name: "Notify" }));

        expect(await screen.findByText("HIGH priority to Pia Patel: Your quiz needs attention")).toBeInTheDocument();
        expect(within(pia).getByRole("button", { name: "Notified" })).toBeDisabled();
    });
});

describe("reports page and the admin bell", () => {
    test("admin bell updates right after a broadcast to everyone", async () => {
        window.sessionStorage.setItem("lms.accessToken", `x.${btoa(JSON.stringify({ role: "ADMIN" })).replace(/=+$/, "")}.y`);
        render(
            <NotificationsProvider pollMs={60000}>
                <NotificationBell />
                <AdminReportsPage />
            </NotificationsProvider>,
        );
        expect(await screen.findByTestId("unread-badge")).toHaveTextContent("3");
        await screen.findAllByTestId("audit-row");

        await userEvent.selectOptions(screen.getByLabelText("Audience"), "ALL");
        await userEvent.type(screen.getByLabelText("Title"), "Fire drill");
        await userEvent.type(screen.getByLabelText("Message"), "At noon");
        await userEvent.click(screen.getByRole("button", { name: "Send" }));

        await waitFor(() => expect(screen.getByTestId("unread-badge")).toHaveTextContent("4"));
        window.sessionStorage.clear();
    });
});
