"use client";

import { useEffect, useState } from "react";

import NotificationBell from "@/components/notifications/NotificationBell";
import NotificationList from "@/components/notifications/NotificationList";
import type { NotificationFilter } from "@/components/notifications/NotificationList";
import { NotificationsProvider, useNotifications } from "@/contexts/NotificationsContext";
import { getApiErrorMessage } from "@/lib/api-error";
import { getNotifications } from "@/services/notification-service";
import type { Notification, Priority } from "@/types/notification";

// Provider wraps this page for now

const PAGE_SIZE = 10;

export default function NotificationsPage() {
    return (
        <NotificationsProvider>
            <NotificationsView />
        </NotificationsProvider>
    );
}

function NotificationsView() {
    const { unreadCount, markAsRead, markAllAsRead } = useNotifications();
    const [filter, setFilter] = useState<NotificationFilter>("all");
    const [priority, setPriority] = useState<Priority | undefined>();
    const [page, setPage] = useState(0);
    const [items, setItems] = useState<Notification[]>([]);
    const [totalPages, setTotalPages] = useState(1);
    const [error, setError] = useState<string | null>(null);

    // Bump to fetch the page again
    const [reloadKey, setReloadKey] = useState(0);

    // Loading until this request returns
    const requestKey = `${page}-${filter}-${priority}-${reloadKey}`;
    const [loadedKey, setLoadedKey] = useState<string | null>(null);
    const loading = loadedKey !== requestKey;

    useEffect(() => {
        let cancelled = false;
        getNotifications(page, PAGE_SIZE, filter === "unread", priority)
            .then((result) => {
                if (cancelled) return;
                setItems(result.content);
                setTotalPages(result.totalPages);
                setError(null);
            })
            .catch((requestError: unknown) => {
                if (!cancelled) {
                    setError(
                        getApiErrorMessage(requestError, "Unable to load notifications. Please try again."),
                    );
                }
            })
            .finally(() => {
                if (!cancelled) setLoadedKey(requestKey);
            });
        return () => {
            cancelled = true;
        };
    }, [page, filter, priority, reloadKey, requestKey]);

    function changeFilter(next: NotificationFilter) {
        setFilter(next);
        setPage(0);
    }
    function changePriority(next?: Priority) {
        setPriority(next);
        setPage(0);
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

    async function handleMarkAll() {
        try {
            await markAllAsRead();
            setReloadKey((key) => key + 1);
        } catch (requestError) {
            setError(getApiErrorMessage(requestError, "Could not mark all notifications as read."));
        }
    }

    return (
        <main className="mx-auto max-w-3xl">
            <div className="mb-6 flex items-center justify-between">
                <div>
                    <h1 className="text-2xl font-bold text-gray-900">Notifications</h1>
                    <p className="text-sm text-gray-500">Updates about your enrolments, assessments and courses.</p>
                </div>
                <NotificationBell />
            </div>

            <NotificationList
                items={items}
                loading={loading}
                error={error}
                filter={filter}
                priority={priority}
                page={page}
                totalPages={totalPages}
                unreadCount={unreadCount}
                onFilterChange={changeFilter}
                onPriorityChange={changePriority}
                onPageChange={setPage}
                onSelect={handleSelect}
                onMarkAll={handleMarkAll}
                onRetry={() => setReloadKey((key) => key + 1)}
            />
        </main>
    );
}
