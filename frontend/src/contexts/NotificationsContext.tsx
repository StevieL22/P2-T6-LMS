"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import type React from "react";

import type { Notification, UnreadCountResponse } from "@/types/notification";
import {
    getUnreadCount,
    markAllAsRead as markAllAsReadRequest,
    markAsRead as markAsReadRequest,
} from "@/services/notification-service";

// Shares the unread count for sync
interface NotificationsContextValue {
    unreadCount: number;
    highUnreadCount: number;
    refreshUnread: () => Promise<void>;
    markAsRead: (notification: Notification) => Promise<void>;
    markAllAsRead: () => Promise<void>;
}

interface NotificationsProviderProps {
    children: React.ReactNode;
    // Temporary until M1 is merged
    enabled?: boolean;
    /** How often to recheck unread */
    pollMs?: number;
}

const NotificationsContext = createContext<NotificationsContextValue | undefined>(undefined);
const NONE: UnreadCountResponse = { count: 0, highCount: 0 };

export function NotificationsProvider({ children, enabled = true, pollMs = 30000 }: NotificationsProviderProps) {
    const [counts, setCounts] = useState<UnreadCountResponse>(NONE);

    const refreshUnread = useCallback(async () => {
        try {
            setCounts(await getUnreadCount());
        } catch {
            // keep the last known count
        }
    }, []);

    // Poll while enabled
    useEffect(() => {
        if (!enabled) return;
        getUnreadCount()
            .then(setCounts)
            .catch(() => {});
        const timer = setInterval(() => {
            if (document.visibilityState === "visible") {
                void refreshUnread();
            }
        }, pollMs);
        return () => clearInterval(timer);
    }, [enabled, pollMs, refreshUnread]);

    // Optimistic update rolled back on failure
    const markAsRead = useCallback(async (notification: Notification) => {
        const high = notification.priority === "HIGH" ? 1 : 0;
        setCounts((c) => ({ count: Math.max(0, c.count - 1), highCount: Math.max(0, c.highCount - high) }));
        try {
            await markAsReadRequest(notification.notificationId);
        } catch (error) {
            setCounts((c) => ({ count: c.count + 1, highCount: c.highCount + high }));
            throw error;
        }
    }, []);

    const markAllAsRead = useCallback(async () => {
        await markAllAsReadRequest();
        setCounts(NONE);
    }, []);

    // Signed out users see zero
    const value = useMemo(
        () => {
            const shown = enabled ? counts : NONE;
            return { unreadCount: shown.count, highUnreadCount: shown.highCount, refreshUnread, markAsRead, markAllAsRead };
        },
        [enabled, counts, refreshUnread, markAsRead, markAllAsRead],
    );

    return <NotificationsContext.Provider value={value}>{children}</NotificationsContext.Provider>;
}

export function useNotifications(): NotificationsContextValue {
    const context = useContext(NotificationsContext);
    if (!context) {
        throw new Error("useNotifications must be used inside a NotificationsProvider");
    }
    return context;
}
