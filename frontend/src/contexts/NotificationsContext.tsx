"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import type React from "react";

import { useAuth } from "@/contexts/AuthContext";
import type { Notification, UnreadCountResponse } from "@/types/notification";
import { getApiErrorMessage } from "@/lib/api-error";
import {
    getUnreadCount,
    markAllAsRead as markAllAsReadRequest,
    markAsRead as markAsReadRequest,
} from "@/services/notification-service";

// Shares unread count across pages
interface NotificationsContextValue {
    unreadCount: number;
    highUnreadCount: number;
    error: string | null;
    refreshUnread: () => Promise<void>;
    markAsRead: (notification: Notification) => Promise<void>;
    markAllAsRead: () => Promise<void>;
}

interface NotificationsProviderProps {
    children: React.ReactNode;
    // Off while signed out
    enabled?: boolean;
    /** How often to recheck unread */
    pollMs?: number;
}

const NotificationsContext = createContext<NotificationsContextValue | undefined>(undefined);
const NONE: UnreadCountResponse = { count: 0, highCount: 0 };

export function NotificationsProvider({ children, enabled = true, pollMs = 30000 }: NotificationsProviderProps) {
    const [counts, setCounts] = useState<UnreadCountResponse>(NONE);
    const [error, setError] = useState<string | null>(null);

    const refreshUnread = useCallback(async () => {
        try {
            setCounts(await getUnreadCount());
            setError(null);
        } catch (requestError) {
            setError(getApiErrorMessage(requestError, "Unable to refresh notifications."));
        }
    }, []);

    // Poll while enabled
    useEffect(() => {
        if (!enabled) return;
        getUnreadCount()
            .then((data) => {
                setCounts(data);
                setError(null);
            })
            .catch((requestError: unknown) => {
                setError(getApiErrorMessage(requestError, "Unable to refresh notifications."));
            });
        const timer = setInterval(() => {
            if (document.visibilityState === "visible") {
                void refreshUnread();
            }
        }, pollMs);
        // Refresh at once on return
        const onReturn = () => {
            if (document.visibilityState === "visible") {
                void refreshUnread();
            }
        };
        document.addEventListener("visibilitychange", onReturn);
        window.addEventListener("focus", onReturn);
        return () => {
            clearInterval(timer);
            document.removeEventListener("visibilitychange", onReturn);
            window.removeEventListener("focus", onReturn);
        };
    }, [enabled, pollMs, refreshUnread]);

    // Optimistic update with rollback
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
            return {
                unreadCount: shown.count,
                highUnreadCount: shown.highCount,
                error,
                refreshUnread,
                markAsRead,
                markAllAsRead,
            };
        },
        [enabled, counts, error, refreshUnread, markAsRead, markAllAsRead],
    );

    return <NotificationsContext.Provider value={value}>{children}</NotificationsContext.Provider>;
}

/** Bell state after sign in */
export function SignedInNotifications({ children }: { children: React.ReactNode }) {
    const { isAuthenticated } = useAuth();
    return <NotificationsProvider enabled={isAuthenticated}>{children}</NotificationsProvider>;
}

/** Safe outside a provider */
export function useOptionalNotifications(): NotificationsContextValue | undefined {
    return useContext(NotificationsContext);
}

export function useNotifications(): NotificationsContextValue {
    const context = useContext(NotificationsContext);
    if (!context) {
        throw new Error("useNotifications must be used inside a NotificationsProvider");
    }
    return context;
}
