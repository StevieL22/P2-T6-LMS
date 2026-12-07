"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";

import NotificationItem from "@/components/notifications/NotificationItem";
import { useNotifications, useOptionalNotifications } from "@/contexts/NotificationsContext";
import { getApiErrorMessage } from "@/lib/api-error";
import { getTopNotifications } from "@/services/notification-service";
import type { Notification } from "@/types/notification";

const DROPDOWN_SIZE = 5;

/** Hidden outside a provider */
export default function NotificationBell() {
    return useOptionalNotifications() ? <BellView /> : null;
}

/** Bell with most urgent first */
function BellView() {
    const { unreadCount, highUnreadCount, markAsRead, error: unreadError } = useNotifications();
    const [open, setOpen] = useState(false);
    const [items, setItems] = useState<Notification[]>([]);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const containerRef = useRef<HTMLDivElement>(null);
    const panelRef = useRef<HTMLDivElement>(null);
    // Panel escapes the nav styles
    const [position, setPosition] = useState({ top: 0, right: 0 });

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

    // Close on outside click
    useEffect(() => {
        if (!open) return;
        function handleClick(event: MouseEvent) {
            const target = event.target as Node;
            if (!containerRef.current?.contains(target) && !panelRef.current?.contains(target)) setOpen(false);
        }
        const close = () => setOpen(false);
        function handleKey(event: KeyboardEvent) {
            if (event.key === "Escape") setOpen(false);
        }
        document.addEventListener("mousedown", handleClick);
        document.addEventListener("keydown", handleKey);
        window.addEventListener("resize", close);
        window.addEventListener("scroll", close);
        return () => {
            document.removeEventListener("mousedown", handleClick);
            document.removeEventListener("keydown", handleKey);
            window.removeEventListener("resize", close);
            window.removeEventListener("scroll", close);
        };
    }, [open]);

    function toggle() {
        if (!open) {
            const rect = containerRef.current?.getBoundingClientRect();
            if (rect) setPosition({ top: rect.bottom + 8, right: Math.max(8, window.innerWidth - rect.right) });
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
                className="relative rounded-full p-2 text-text-secondary hover:bg-surface-subtle"
            >
                <svg aria-hidden="true" viewBox="0 0 24 24" className="h-6 w-6" fill="none" stroke="currentColor" strokeWidth="2">
                    <path d="M15 17h5l-1.4-1.4A2 2 0 0 1 18 14.2V11a6 6 0 0 0-4-5.7V5a2 2 0 1 0-4 0v.3A6 6 0 0 0 6 11v3.2a2 2 0 0 1-.6 1.4L4 17h5m6 0v1a3 3 0 1 1-6 0v-1m6 0H9" />
                </svg>
                {unreadCount > 0 && (
                    <span
                        data-testid="unread-badge"
                        data-high={highUnreadCount > 0}
                        className={`absolute -right-0.5 -top-0.5 min-w-5 rounded-full px-1 text-center text-xs font-semibold leading-5 text-white ${highUnreadCount > 0 ? "bg-danger" : "bg-primary"}`}
                    >
                        {unreadCount > 9 ? "9+" : unreadCount}
                    </span>
                )}
            </button>

            {open && createPortal(
                <div
                    ref={panelRef}
                    role="dialog"
                    aria-label="Latest notifications"
                    style={{ top: position.top, right: position.right }}
                    className="ui-card fixed z-50 w-[min(24rem,calc(100vw-1rem))] overflow-hidden"
                >
                    <div className="flex items-baseline justify-between border-b border-border px-5 py-3">
                        <p className="text-sm font-semibold text-text">Notifications</p>
                        <p className="text-xs text-muted tabular-nums">{unreadCount === 0 ? "All read" : `${unreadCount} unread`}</p>
                    </div>
                    {(error || unreadError) && (
                        <p role="alert" className="px-5 py-2 text-sm text-danger">
                            {error ?? unreadError}
                        </p>
                    )}
                    {loading ? (
                        <p className="px-5 py-8 text-center text-sm text-muted">Loading...</p>
                    ) : items.length === 0 ? (
                        <p className="px-5 py-8 text-center text-sm text-muted">You&apos;re all caught up.</p>
                    ) : (
                        <ul className="max-h-[min(28rem,70vh)] divide-y divide-border overflow-y-auto">
                            {items.map((n) => (
                                <NotificationItem key={n.notificationId} notification={n} onSelect={handleSelect} onOpen={() => setOpen(false)} compact />
                            ))}
                        </ul>
                    )}
                    <Link
                        href="/notifications"
                        onClick={() => setOpen(false)}
                        className="block border-t border-border bg-surface-subtle px-5 py-2.5 text-center text-sm font-medium text-primary no-underline hover:bg-primary-soft"
                    >
                        View all
                    </Link>
                </div>,
                document.body,
            )}
        </div>
    );
}
