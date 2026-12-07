import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { act, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import NotificationsPage from "@/app/(protected)/notifications/page";
import NotificationBell from "@/components/notifications/NotificationBell";
import NotificationItem, { notificationLink, timeAgo } from "@/components/notifications/NotificationItem";
import NotificationList from "@/components/notifications/NotificationList";
import { NotificationsProvider, useNotifications } from "@/contexts/NotificationsContext";
import api from "@/services/api";
import { MOCK_NOTIFICATIONS } from "@/services/mocks/notifications.mock";
import { addMockNotification, markAllAsRead, resetMockNotifications } from "@/services/notification-service";

// Used by API mode tests
jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn(), patch: jest.fn() },
}));

const mockedApi = api as unknown as { get: jest.Mock; patch: jest.Mock };

beforeEach(() => {
    process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    resetMockNotifications();
    jest.clearAllMocks();
});

const unreadItem = MOCK_NOTIFICATIONS.find((n) => !n.isRead)!;

// Default props for NotificationList
const listProps = {
    items: MOCK_NOTIFICATIONS.slice(0, 3),
    loading: false,
    error: null,
    filter: "all" as const,
    page: 0,
    totalPages: 1,
    unreadCount: 2,
    onFilterChange: jest.fn(),
    onPriorityChange: jest.fn(),
    onPageChange: jest.fn(),
    onSelect: jest.fn(),
    onMarkAll: jest.fn(),
    onRetry: jest.fn(),
};

describe("timeAgo", () => {
    const now = Date.parse("2026-12-02T12:00:00Z");

    test.each([
        ["2026-12-02T11:59:40Z", "just now"],
        ["2026-12-02T11:55:00Z", "5 min ago"],
        ["2026-12-02T10:00:00Z", "2 h ago"],
        ["2026-11-29T12:00:00Z", "3 d ago"],
    ])("%s is %s", (date, expected) => {
        expect(timeAgo(date, now)).toBe(expected);
    });
});

describe("NotificationItem", () => {
    test("marks unread items and reports clicks", async () => {
        const onSelect = jest.fn();
        render(
            <ul>
                <NotificationItem notification={unreadItem} onSelect={onSelect} />
            </ul>,
        );

        expect(screen.getByTestId("notification-item")).toHaveAttribute("data-unread", "true");
        expect(screen.getByText("(unread)", { exact: false })).toBeInTheDocument();

        await userEvent.click(screen.getByRole("button"));
        expect(onSelect).toHaveBeenCalledWith(unreadItem.notificationId);
    });
});

describe("priority", () => {
    const high = MOCK_NOTIFICATIONS.find((n) => n.priority === "HIGH")!;

    test("each item shows its priority", () => {
        render(
            <ul>
                <NotificationItem notification={high} onSelect={jest.fn()} />
            </ul>,
        );

        expect(screen.getByTestId("notification-item")).toHaveAttribute("data-priority", "HIGH");
        expect(screen.getByText("High")).toBeInTheDocument();
    });

    test("links open the right module page", () => {
        const base = { ...high, title: "Any", notificationType: "SYSTEM" as const };
        expect(notificationLink({ ...base, notificationType: "REVIEW_MODERATED" })?.href).toBe("/reviews");
        expect(notificationLink({ ...base, title: "Your trainer asked for feedback" })?.href).toBe("/reviews#feedback-requests");
        expect(notificationLink({ ...base, notificationType: "COURSE_PUBLISHED" })?.href).toBe("/courses");
        expect(notificationLink({ ...base, notificationType: "ATTEMPT_GRADED" })?.href).toBe("/enrolments");
        expect(notificationLink({ ...base, notificationType: "COURSE_COMPLETED" })?.href).toBe("/enrolments");
        expect(notificationLink({ ...base, notificationType: "ENROLMENT_CREATED" })).toBeNull();
        expect(notificationLink(base)).toBeNull();
    });

    test("opening a link also marks it read", async () => {
        const selected: number[] = [];
        render(
            <ul>
                <NotificationItem notification={{ ...high, notificationType: "COURSE_PUBLISHED" }} onSelect={(id) => selected.push(id)} />
            </ul>,
        );
        const link = screen.getByRole("link", { name: "Browse courses" });
        link.addEventListener("click", (event) => event.preventDefault());
        await userEvent.click(link);
        expect(selected).toEqual([high.notificationId]);
    });

    test("bell puts HIGH first and turns red until it is read", async () => {
        render(
            <NotificationsProvider>
                <NotificationBell />
            </NotificationsProvider>,
        );
        expect(await screen.findByTestId("unread-badge")).toHaveAttribute("data-high", "true");
        await userEvent.click(screen.getByTestId("notification-bell"));

        const [first] = await screen.findAllByTestId("notification-item");
        expect(first).toHaveAttribute("data-priority", "HIGH");
        await userEvent.click(within(first).getByRole("button"));

        await waitFor(() => expect(screen.getByTestId("unread-badge")).toHaveAttribute("data-high", "false"));
    });

    test("list reports a priority choice", async () => {
        const onPriorityChange = jest.fn();
        render(<NotificationList {...listProps} onPriorityChange={onPriorityChange} />);

        await userEvent.selectOptions(screen.getByLabelText("Priority"), "HIGH");
        expect(onPriorityChange).toHaveBeenCalledWith("HIGH");
    });

    test("page filters to HIGH only", async () => {
        render(<NotificationsPage />);
        await screen.findAllByTestId("notification-item");

        await userEvent.selectOptions(screen.getByLabelText("Priority"), "HIGH");

        const list = screen.getByRole("region", { name: "Notifications list" });
        await waitFor(() => expect(within(list).getAllByTestId("notification-item")).toHaveLength(1));
        expect(within(list).getByTestId("notification-item")).toHaveAttribute("data-priority", "HIGH");
    });
});

describe("NotificationList", () => {
    test("shows a loading message", () => {
        render(<NotificationList {...listProps} loading />);
        expect(screen.getByText("Loading notifications...")).toBeInTheDocument();
    });

    test("shows an error with Retry", async () => {
        const onRetry = jest.fn();
        render(<NotificationList {...listProps} error="Something broke" onRetry={onRetry} />);

        expect(screen.getByRole("alert")).toHaveTextContent("Something broke");
        await userEvent.click(screen.getByRole("button", { name: "Retry" }));
        expect(onRetry).toHaveBeenCalled();
    });

    test("shows the empty state and disables Mark all read at 0 unread", () => {
        render(<NotificationList {...listProps} items={[]} unreadCount={0} filter="unread" />);

        expect(screen.getByText("No unread notifications.")).toBeInTheDocument();
        expect(screen.getByTestId("mark-all-read")).toBeDisabled();
    });

    test("disables Next on the last page and steps back with Previous", async () => {
        const onPageChange = jest.fn();
        render(<NotificationList {...listProps} page={1} totalPages={2} onPageChange={onPageChange} />);

        expect(screen.getByText("Page 2 of 2")).toBeInTheDocument();
        expect(screen.getByRole("button", { name: "Next" })).toBeDisabled();
        await userEvent.click(screen.getByRole("button", { name: "Previous" }));
        expect(onPageChange).toHaveBeenCalledWith(0);
    });

    test("switches tabs", async () => {
        const onFilterChange = jest.fn();
        render(<NotificationList {...listProps} filter="unread" onFilterChange={onFilterChange} />);

        await userEvent.click(screen.getByRole("tab", { name: "All" }));
        expect(onFilterChange).toHaveBeenCalledWith("all");
    });
});

describe("NotificationBell", () => {
    function renderBell() {
        render(
            <NotificationsProvider>
                <NotificationBell />
            </NotificationsProvider>,
        );
    }

    test("shows the unread count and the newest 5 when opened", async () => {
        renderBell();

        expect(await screen.findByTestId("unread-badge")).toHaveTextContent("6");
        await userEvent.click(screen.getByTestId("notification-bell"));

        expect(await screen.findAllByTestId("notification-item")).toHaveLength(5);
        expect(screen.getByRole("link", { name: "View all" })).toHaveAttribute("href", "/notifications");
    });

    test("clicking an unread item lowers the badge", async () => {
        renderBell();
        await screen.findByTestId("unread-badge");
        await userEvent.click(screen.getByTestId("notification-bell"));

        const [first] = await screen.findAllByTestId("notification-item");
        await userEvent.click(within(first).getByRole("button"));

        await waitFor(() => expect(screen.getByTestId("unread-badge")).toHaveTextContent("5"));
    });

    test("puts the item back to unread if marking it fails", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        mockedApi.get.mockImplementation(async (url: string) =>
            url.endsWith("unread-count") ? { data: { count: 6, highCount: 0 } } : { data: MOCK_NOTIFICATIONS.slice(0, 5) },
        );
        mockedApi.patch.mockRejectedValueOnce(new Error("down"));
        renderBell();
        await screen.findByTestId("unread-badge");
        await userEvent.click(screen.getByTestId("notification-bell"));

        const [first] = await screen.findAllByTestId("notification-item");
        await userEvent.click(within(first).getByRole("button"));

        await waitFor(() => expect(screen.getByTestId("unread-badge")).toHaveTextContent("6"));
        expect(screen.getAllByTestId("notification-item")[0]).toHaveAttribute("data-unread", "true");
    });

    test("ignores clicks on items that are already read", async () => {
        await markAllAsRead();
        render(
            <NotificationsProvider>
                <NotificationBell />
            </NotificationsProvider>,
        );
        await userEvent.click(screen.getByTestId("notification-bell"));

        const [first] = await screen.findAllByTestId("notification-item");
        await userEvent.click(within(first).getByRole("button"));
        expect(first).toHaveAttribute("data-unread", "false");
        expect(screen.queryByTestId("unread-badge")).not.toBeInTheDocument();
    });

    test("closes on a click outside", async () => {
        render(
            <NotificationsProvider>
                <p>Outside</p>
                <NotificationBell />
            </NotificationsProvider>,
        );
        await userEvent.click(screen.getByTestId("notification-bell"));
        await screen.findAllByTestId("notification-item");

        await userEvent.click(screen.getByText("Outside"));
        expect(screen.queryByTestId("notification-item")).not.toBeInTheDocument();
    });

    test("closes on Escape", async () => {
        renderBell();
        await userEvent.click(screen.getByTestId("notification-bell"));
        await screen.findAllByTestId("notification-item");

        await userEvent.keyboard("{Escape}");
        expect(screen.queryByTestId("notification-item")).not.toBeInTheDocument();
    });
});

describe("NotificationsProvider", () => {
    function Count() {
        return <p>Unread: {useNotifications().unreadCount}</p>;
    }

    test("polls for a new unread count", async () => {
        render(
            <NotificationsProvider pollMs={200}>
                <Count />
            </NotificationsProvider>,
        );
        expect(await screen.findByText("Unread: 6")).toBeInTheDocument();

        await markAllAsRead();

        expect(await screen.findByText("Unread: 0", {}, { timeout: 2000 })).toBeInTheDocument();
    });

    test("useNotifications needs a provider", () => {
        const consoleSpy = jest.spyOn(console, "error").mockImplementation(() => {});
        expect(() => render(<Count />)).toThrow("useNotifications must be used inside a NotificationsProvider");
        consoleSpy.mockRestore();
    });

    test("shows 0 when disabled", () => {
        render(
            <NotificationsProvider enabled={false}>
                <Count />
            </NotificationsProvider>,
        );
        expect(screen.getByText("Unread: 0")).toBeInTheDocument();
    });
});

describe("Notifications page", () => {
    test("lists the first page and pages forward", async () => {
        render(<NotificationsPage />);
        const list = await screen.findByRole("region", { name: "Notifications list" });

        expect(await within(list).findAllByTestId("notification-item")).toHaveLength(10);
        await userEvent.click(screen.getByRole("button", { name: "Next" }));
        await waitFor(() => expect(within(list).getAllByTestId("notification-item")).toHaveLength(2));
    });

    test("mark all read on the Unread tab leaves the empty state", async () => {
        render(<NotificationsPage />);
        await screen.findAllByTestId("notification-item");

        await userEvent.click(await screen.findByRole("tab", { name: "Unread (6)" }));
        await waitFor(() => expect(screen.getAllByTestId("notification-item")).toHaveLength(6));

        await userEvent.click(screen.getByTestId("mark-all-read"));

        expect(await screen.findByText("No unread notifications.")).toBeInTheDocument();
        expect(screen.queryByTestId("unread-badge")).not.toBeInTheDocument();
    });
});

describe("shared bell across the app", () => {
    const fresh = { ...unreadItem, notificationId: 999, title: "Exam moved", priority: "HIGH" as const };

    test("bell hides itself without a provider", () => {
        const { container } = render(<NotificationBell />);
        expect(container).toBeEmptyDOMElement();
    });

    test("refreshes at once when the window regains focus", async () => {
        render(
            <NotificationsProvider pollMs={60000}>
                <NotificationBell />
            </NotificationsProvider>,
        );
        expect(await screen.findByTestId("unread-badge")).toHaveTextContent("6");

        addMockNotification(fresh);
        act(() => {
            fireEvent.focus(window);
        });

        await waitFor(() => expect(screen.getByTestId("unread-badge")).toHaveTextContent("7"));
    });

    test("page uses the layout bell and reloads on new items", async () => {
        render(
            <NotificationsProvider pollMs={60000}>
                <NotificationBell />
                <NotificationsPage />
            </NotificationsProvider>,
        );
        const list = await screen.findByRole("region", { name: "Notifications list" });
        await within(list).findAllByTestId("notification-item");
        expect(screen.getAllByTestId("unread-badge")).toHaveLength(1);

        addMockNotification(fresh);
        act(() => {
            fireEvent.focus(window);
        });

        expect(await within(list).findByText("Exam moved")).toBeInTheDocument();
        await userEvent.click(within(list).getByText("Exam moved"));
        await waitFor(() => expect(screen.getByTestId("unread-badge")).toHaveTextContent("6"));
    });
});
