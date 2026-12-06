import api from "@/services/api";
import { MOCK_ADMIN_NOTIFICATIONS, MOCK_NOTIFICATIONS, MOCK_TRAINER_NOTIFICATIONS } from "@/services/mocks/notifications.mock";
import type { Notification, Page, Priority, UnreadCountResponse } from "@/types/notification";

// Mock mode uses in memory data
const BASE = "/api/v1/notifications";

export function isMockMode(): boolean {
    return process.env.NEXT_PUBLIC_USE_MOCKS === "true";
}

export type MockRole = "ADMIN" | "TRAINER" | "LEARNER";

const SEED: Record<MockRole, Notification[]> = {
    ADMIN: MOCK_ADMIN_NOTIFICATIONS,
    TRAINER: MOCK_TRAINER_NOTIFICATIONS,
    LEARNER: MOCK_NOTIFICATIONS,
};

function freshStores(): Record<MockRole, Notification[]> {
    return {
        ADMIN: SEED.ADMIN.map((n) => ({ ...n })),
        TRAINER: SEED.TRAINER.map((n) => ({ ...n })),
        LEARNER: SEED.LEARNER.map((n) => ({ ...n })),
    };
}

// One working inbox per role
let mockStores = freshStores();

/** Resets mock data between tests */
export function resetMockNotifications(): void {
    mockStores = freshStores();
}

// Role from the signed in token
export function mockRole(): MockRole {
    try {
        const token = window.sessionStorage.getItem("lms.accessToken");
        const payload = token?.split(".")[1];
        if (!payload) return "LEARNER";
        const role = JSON.parse(atob(payload.replace(/-/g, "+").replace(/_/g, "/"))).role;
        return role === "ADMIN" || role === "TRAINER" ? role : "LEARNER";
    } catch {
        return "LEARNER";
    }
}

function inbox(): Notification[] {
    return mockStores[mockRole()];
}

function delay(ms = 300): Promise<void> {
    return new Promise((resolve) => setTimeout(resolve, ms));
}

const RANK: Record<Priority, number> = { HIGH: 0, MEDIUM: 1, LOW: 2 };

/** Adds a mock notification on top */
export function addMockNotification(notification: Notification, roles: MockRole[] = ["LEARNER"]): void {
    roles.forEach((role) => {
        mockStores[role] = [{ ...notification }, ...mockStores[role]];
    });
}

export async function getNotifications(page = 0, size = 10, unreadOnly = false, priority?: Priority): Promise<Page<Notification>> {
    if (isMockMode()) {
        await delay();
        const filtered = inbox().filter((n) => (!unreadOnly || !n.isRead) && (!priority || n.priority === priority));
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
        const unread = inbox().filter((n) => !n.isRead).sort((a, b) => RANK[a.priority] - RANK[b.priority]);
        return [...unread, ...inbox().filter((n) => n.isRead)].slice(0, limit);
    }
    const response = await api.get<Notification[]>(`${BASE}/top`, { params: { limit } });
    return response.data;
}

export async function getUnreadCount(): Promise<UnreadCountResponse> {
    if (isMockMode()) {
        await delay(100);
        const unread = inbox().filter((n) => !n.isRead);
        return { count: unread.length, highCount: unread.filter((n) => n.priority === "HIGH").length };
    }
    const response = await api.get<UnreadCountResponse>(`${BASE}/unread-count`);
    return response.data;
}

export async function markAsRead(notificationId: number): Promise<Notification> {
    if (isMockMode()) {
        await delay(150);
        const item = inbox().find((n) => n.notificationId === notificationId);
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
        const unread = inbox().filter((n) => !n.isRead);
        unread.forEach((n) => {
            n.isRead = true;
            n.readAt = now;
        });
        return unread.length;
    }
    const response = await api.patch<{ updated: number }>(`${BASE}/read-all`);
    return response.data.updated;
}
