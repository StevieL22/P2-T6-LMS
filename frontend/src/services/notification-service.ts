import api from "@/services/api";
import { MOCK_NOTIFICATIONS } from "@/services/mocks/notifications.mock";
import type { Notification, Page, Priority, UnreadCountResponse } from "@/types/notification";

// Mock mode uses in memory data
const BASE = "/api/v1/notifications";

export function isMockMode(): boolean {
    return process.env.NEXT_PUBLIC_USE_MOCKS === "true";
}

// A working copy of the mocks.
let mockStore: Notification[] = MOCK_NOTIFICATIONS.map((n) => ({ ...n }));

/** Resets mock data between tests */
export function resetMockNotifications(): void {
    mockStore = MOCK_NOTIFICATIONS.map((n) => ({ ...n }));
}

function delay(ms = 300): Promise<void> {
    return new Promise((resolve) => setTimeout(resolve, ms));
}

const RANK: Record<Priority, number> = { HIGH: 0, MEDIUM: 1, LOW: 2 };

/** Adds a mock notification on top */
export function addMockNotification(notification: Notification): void {
    mockStore = [notification, ...mockStore];
}

export async function getNotifications(page = 0, size = 10, unreadOnly = false, priority?: Priority): Promise<Page<Notification>> {
    if (isMockMode()) {
        await delay();
        const filtered = mockStore.filter((n) => (!unreadOnly || !n.isRead) && (!priority || n.priority === priority));
        const start = page * size;

        return {
            content: filtered.slice(start, start + size),
            page,
            size,
            totalElements: filtered.length,
            totalPages: Math.max(1, Math.ceil(filtered.length / size)),
        };
    }
    const response = await api.get<Page<Notification>>(BASE, { params: { page, size, unreadOnly, priority } });
    return response.data;
}

// Unread by urgency then recent read
export async function getTopNotifications(limit = 5): Promise<Notification[]> {
    if (isMockMode()) {
        await delay();
        const unread = mockStore.filter((n) => !n.isRead).sort((a, b) => RANK[a.priority] - RANK[b.priority]);
        return [...unread, ...mockStore.filter((n) => n.isRead)].slice(0, limit);
    }
    const response = await api.get<Notification[]>(`${BASE}/top`, { params: { limit } });
    return response.data;
}

export async function getUnreadCount(): Promise<UnreadCountResponse> {
    if (isMockMode()) {
        await delay(100);
        const unread = mockStore.filter((n) => !n.isRead);
        return { count: unread.length, highCount: unread.filter((n) => n.priority === "HIGH").length };
    }
    const response = await api.get<UnreadCountResponse>(`${BASE}/unread-count`);
    return response.data;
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
