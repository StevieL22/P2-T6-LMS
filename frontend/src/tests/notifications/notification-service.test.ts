import { beforeEach, describe, expect, test } from "@jest/globals";

import api from "@/services/api";
import { MOCK_NOTIFICATIONS } from "@/services/mocks/notifications.mock";
import {
    addMockNotification,
    getNotifications,
    getTopNotifications,
    getUnreadCount,
    markAllAsRead,
    markAsRead,
    resetMockNotifications,
} from "@/services/notification-service";

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn(), patch: jest.fn() },
}));

const mockedApi = api as unknown as { get: jest.Mock; patch: jest.Mock };

describe("notification service in mock mode", () => {
    beforeEach(() => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "true";
        resetMockNotifications();
        jest.clearAllMocks();
    });

    test("pages through the 12 mock notifications", async () => {
        const first = await getNotifications(0, 10);
        const second = await getNotifications(1, 10);

        expect(first.content).toHaveLength(10);
        expect(second.content).toHaveLength(2);
        expect(first.totalElements).toBe(12);
        expect(first.totalPages).toBe(2);
        expect(mockedApi.get).not.toHaveBeenCalled();
    });

    test("filters to unread only", async () => {
        const result = await getNotifications(0, 10, true);

        expect(result.totalElements).toBe(6);
        expect(result.content.every((n) => !n.isRead)).toBe(true);
    });

    test("marking one as read lowers the unread count", async () => {
        expect(await getUnreadCount()).toEqual({ count: 6, highCount: 1 });

        const updated = await markAsRead(1);

        expect(updated.isRead).toBe(true);
        expect(updated.readAt).not.toBeNull();
        expect(await getUnreadCount()).toEqual({ count: 5, highCount: 1 });
    });

    test("mark all read returns how many changed", async () => {
        expect(await markAllAsRead()).toBe(6);
        expect(await getUnreadCount()).toEqual({ count: 0, highCount: 0 });
    });

    test("filters by priority", async () => {
        const result = await getNotifications(0, 10, false, "LOW");

        expect(result.content.length).toBeGreaterThan(0);
        expect(result.content.every((n) => n.priority === "LOW")).toBe(true);
    });

    test("top list is unread by urgency then read", async () => {
        const top = await getTopNotifications(8);

        expect(top[0].priority).toBe("HIGH");
        expect(top.slice(0, 6).every((n) => !n.isRead)).toBe(true);
        expect(top.slice(6).every((n) => n.isRead)).toBe(true);
        expect(await getTopNotifications(3)).toHaveLength(3);
    });

    test("added notifications appear first", async () => {
        addMockNotification({ ...MOCK_NOTIFICATIONS[0], notificationId: 99, title: "Fresh" });

        const result = await getNotifications(0, 10);
        expect(result.content[0].title).toBe("Fresh");
    });

    test("an unknown id is rejected", async () => {
        await expect(markAsRead(999)).rejects.toThrow("Notification 999 not found");
    });
});

describe("notification service against the API", () => {
    beforeEach(() => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        jest.clearAllMocks();
    });

    test("calls the M6 endpoints", async () => {
        mockedApi.get.mockResolvedValueOnce({ data: { content: [], page: 0, size: 10, totalElements: 0, totalPages: 1 } });
        mockedApi.get.mockResolvedValueOnce({ data: { count: 3, highCount: 1 } });
        mockedApi.patch.mockResolvedValueOnce({ data: { notificationId: 4, isRead: true } });
        mockedApi.patch.mockResolvedValueOnce({ data: { updated: 2 } });

        await getNotifications(0, 10, true);
        expect(await getUnreadCount()).toEqual({ count: 3, highCount: 1 });
        await markAsRead(4);
        expect(await markAllAsRead()).toBe(2);

        expect(mockedApi.get).toHaveBeenNthCalledWith(1, "/api/v1/notifications", {
            params: { page: 0, size: 10, unreadOnly: true, priority: undefined },
        });
        expect(mockedApi.get).toHaveBeenNthCalledWith(2, "/api/v1/notifications/unread-count");
        expect(mockedApi.patch).toHaveBeenNthCalledWith(1, "/api/v1/notifications/4/read");
        expect(mockedApi.patch).toHaveBeenNthCalledWith(2, "/api/v1/notifications/read-all");
    });

    test("asks the API for the bell list", async () => {
        mockedApi.get.mockResolvedValueOnce({ data: [] });

        await getTopNotifications(5);

        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/notifications/top", { params: { limit: 5 } });
    });
});
