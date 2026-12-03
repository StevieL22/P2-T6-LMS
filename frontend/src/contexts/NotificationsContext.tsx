"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import type React from "react";

import {
    getUnreadCount,
    markAllAsRead as markAllAsReadRequest,
    markAsRead as markAsReadRequest,
} from "@/services/notification-service";

// Shares the unread count for sync
interface NotificationsContextValue {
    unreadCount: number;
    refreshUnread: () => Promise<void>;
    markAsRead: (notificationId: number) => Promise<void>;
    markAllAsRead: () => Promise<void>;
}

interface NotificationsProviderProps {
    children: React.ReactNode;
    // while m1's being devloped itll be temp
    enabled?: boolean;
    /** How often to re check unread count. */
    pollMs?: number;
}

const NotificationsContext = createContext<NotificationsContextValue | undefined>(undefined);

export function NotificationsProvider({ children, enabled = true, pollMs = 30000 }: NotificationsProviderProps) {
    const [unreadCount, setUnreadCount] = useState(0);

    const refreshUnread = useCallback(async () => {
        try {
            setUnreadCount(await getUnreadCount());
        } catch {
            // keep the last known count
        }
    }, []);

    // Poll while enabled
    useEffect(() => {
        if (!enabled) return;
        getUnreadCount()
            .then(setUnreadCount)
            .catch(() => {});
        const timer = setInterval(() => {
            if (document.visibilityState === "visible") {
                void refreshUnread();
            }
        }, pollMs);
        return () => clearInterval(timer);
    }, [enabled, pollMs, refreshUnread]);

    // Optimistic: drop the count and put it back if the request fails
    const markAsRead = useCallback(async (notificationId: number) => {
        setUnreadCount((count) => Math.max(0, count - 1));
        try {
            await markAsReadRequest(notificationId);
        } catch (error) {
            setUnreadCount((count) => count + 1);
            throw error;
        }
    }, []);

    const markAllAsRead = useCallback(async () => {
        await markAllAsReadRequest();
        setUnreadCount(0);
    }, []);

    // Signed out shows 0 without clearing it
    const value = useMemo(
        () => ({ unreadCount: enabled ? unreadCount : 0, refreshUnread, markAsRead, markAllAsRead }),
        [enabled, unreadCount, refreshUnread, markAsRead, markAllAsRead],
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
