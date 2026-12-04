"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";

import NotificationItem from "@/components/notifications/NotificationItem";
import { useNotifications } from "@/contexts/NotificationsContext";
import { getApiErrorMessage } from "@/lib/api-error";
import { getTopNotifications } from "@/services/notification-service";
import type { Notification } from "@/types/notification";

const DROPDOWN_SIZE = 5;

/** Bell with most urgent first */
export default function NotificationBell() {
    const { unreadCount, highUnreadCount, markAsRead, error: unreadError } = useNotifications();
    const [open, setOpen] = useState(false);
    const [items, setItems] = useState<Notification[]>([]);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const containerRef = useRef<HTMLDivElement>(null);

    // Reload top list when opened
    useEffect(() => {
        if (!open) return;
        let cancelled = false;
        getTopNotifications(DROPDOWN_SIZE)
            .then((top) => {
                if (!cancelled) setItems(top);
            })
            .catch((requestError: unknown) => {
                if (cancelled) return;
                setError(getApiErrorMessage(requestError, "Unable to load notifications."));
            })
            .finally(() => {
                if (!cancelled) setLoading(false);
            });
        return () => {
            cancelled = true;
        };
    }, [open]);

    // Close on outside click or Escape
    useEffect(() => {
        if (!open) return;
        function handleClick(event: MouseEvent) {
            if (!containerRef.current?.contains(event.target as Node)) setOpen(false);
        }
        function handleKey(event: KeyboardEvent) {
            if (event.key === "Escape") setOpen(false);
        }
        document.addEventListener("mousedown", handleClick);
        document.addEventListener("keydown", handleKey);
        return () => {
            document.removeEventListener("mousedown", handleClick);
            document.removeEventListener("keydown", handleKey);
        };
    }, [open]);

    function toggle() {
        if (!open) {
            setLoading(true);
            setError(null);
        }
        setOpen(!open);
    }

    async function handleSelect(notificationId: number) {
        const item = items.find((n) => n.notificationId === notificationId);
        if (!item || item.isRead) return;
        setItems((current) =>
            current.map((n) => (n.notificationId === notificationId ? { ...n, isRead: true } : n)),
        );
        try {
            await markAsRead(item);
        } catch (requestError) {
            setItems((current) =>
                current.map((n) => (n.notificationId === notificationId ? { ...n, isRead: false } : n)),
            );
            setError(getApiErrorMessage(requestError, "Could not mark that notification as read."));
        }
    }

    return (
        <div ref={containerRef} className="relative">
            <button
                type="button"
                data-testid="notification-bell"
                aria-label={`Notifications, ${unreadCount} unread, ${highUnreadCount} high priority`}
                aria-expanded={open}
                onClick={toggle}
                className="relative rounded-full p-2 text-gray-700 hover:bg-gray-100"
            >
                <svg aria-hidden="true" viewBox="0 0 24 24" className="h-6 w-6" fill="none" stroke="currentColor" strokeWidth="2">
                    <path d="M15 17h5l-1.4-1.4A2 2 0 0 1 18 14.2V11a6 6 0 0 0-4-5.7V5a2 2 0 1 0-4 0v.3A6 6 0 0 0 6 11v3.2a2 2 0 0 1-.6 1.4L4 17h5m6 0v1a3 3 0 1 1-6 0v-1m6 0H9" />
                </svg>
                {unreadCount > 0 && (
                    <span
                        data-testid="unread-badge"
                        data-high={highUnreadCount > 0}
                        className={`absolute -right-0.5 -top-0.5 min-w-5 rounded-full px-1 text-center text-xs font-semibold leading-5 text-white ${highUnreadCount > 0 ? "bg-red-600" : "bg-blue-600"}`}
                    >
                        {unreadCount > 9 ? "9+" : unreadCount}
                    </span>
                )}
            </button>

            {open && (
                <div className="absolute right-0 z-10 mt-2 w-80 overflow-hidden rounded-lg border border-gray-200 bg-white shadow-lg">
                    <p className="border-b border-gray-200 px-4 py-2 text-sm font-semibold text-gray-900">Notifications</p>
                    {(error || unreadError) && (
                        <p role="alert" className="px-4 py-2 text-sm text-red-700">
                            {error ?? unreadError}
                        </p>
                    )}
                    {loading ? (
                        <p className="px-4 py-6 text-center text-sm text-gray-500">Loading...</p>
                    ) : items.length === 0 ? (
                        <p className="px-4 py-6 text-center text-sm text-gray-500">You&apos;re all caught up.</p>
                    ) : (
                        <ul className="divide-y divide-gray-100">
                            {items.map((n) => (
                                <NotificationItem key={n.notificationId} notification={n} onSelect={handleSelect} />
                            ))}
                        </ul>
                    )}
                    <Link
                        href="/notifications"
                        onClick={() => setOpen(false)}
                        className="block border-t border-gray-200 px-4 py-2 text-center text-sm font-medium text-blue-700 hover:bg-gray-50"
                    >
                        View all
                    </Link>
                </div>
            )}
        </div>
    );
}
