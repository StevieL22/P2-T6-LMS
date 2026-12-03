import api from "@/services/api";
import { MOCK_NOTIFICATIONS } from "@/services/mocks/notifications.mock";
import type { Notification, Page, UnreadCountResponse } from "@/types/notification";

// With mocks=true the in memory mock is used
const BASE = "/api/v1/notifications";

export function isMockMode(): boolean {
    return process.env.NEXT_PUBLIC_USE_MOCKS === "true";
}

// A working copy of the mocks.
let mockStore: Notification[] = MOCK_NOTIFICATIONS.map((n) => ({ ...n }));

/** Allows each test to start with fresh mock data. */
export function resetMockNotifications(): void {
    mockStore = MOCK_NOTIFICATIONS.map((n) => ({ ...n }));
}

function delay(ms = 300): Promise<void> {
    return new Promise((resolve) => setTimeout(resolve, ms));
}

export async function getNotifications(page = 0, size = 10, unreadOnly = false): Promise<Page<Notification>> {
    if (isMockMode()) {
        await delay();
        const filtered = unreadOnly ? mockStore.filter((n) => !n.isRead) : mockStore;
        const start = page * size;

        return {
            content: filtered.slice(start, start + size),
            page,
            size,
            totalElements: filtered.length,
            totalPages: Math.max(1, Math.ceil(filtered.length / size)),
        };
    }
    const response = await api.get<Page<Notification>>(BASE, { params: { page, size, unreadOnly } });
    return response.data;
}

export async function getUnreadCount(): Promise<number> {
    if (isMockMode()) {
        await delay(100);
        return mockStore.filter((n) => !n.isRead).length;
    }
    const response = await api.get<UnreadCountResponse>(`${BASE}/unread-count`);
    return response.data.count;
}

export async function markAsRead(notificationId: number): Promise<Notification> {
    if (isMockMode()) {
        await delay(150);
        const item = mockStore.find((n) => n.notificationId === notificationId);
        if (!item) {
            throw new Error(`Notification ${notificationId} not found`);
        }
        if (!item.isRead) {
            item.isRead = true;
            item.readAt = new Date().toISOString();
        }
        return { ...item };
    }
    const response = await api.patch<Notification>(`${BASE}/${notificationId}/read`);
    return response.data;
}

export async function markAllAsRead(): Promise<number> {
    if (isMockMode()) {
        await delay(150);
        const now = new Date().toISOString();
        const unread = mockStore.filter((n) => !n.isRead);
        unread.forEach((n) => {
            n.isRead = true;
            n.readAt = now;
        });
        return unread.length;
    }
    const response = await api.patch<{ updated: number }>(`${BASE}/read-all`);
    return response.data.updated;
}
