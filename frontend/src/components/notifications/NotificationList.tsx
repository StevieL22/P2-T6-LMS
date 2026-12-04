import NotificationItem from "@/components/notifications/NotificationItem";
import type { Notification, Priority } from "@/types/notification";

export type NotificationFilter = "all" | "unread";

interface NotificationListProps {
    items: Notification[];
    loading: boolean;
    error: string | null;
    filter: NotificationFilter;
    priority?: Priority;
    page: number;
    totalPages: number;
    unreadCount: number;
    onFilterChange: (filter: NotificationFilter) => void;
    onPriorityChange: (priority?: Priority) => void;
    onPageChange: (page: number) => void;
    onSelect: (notificationId: number) => void;
    onMarkAll: () => void;
    onRetry: () => void;
}

/** All /Unread tabs */
export default function NotificationList({
    items,
    loading,
    error,
    filter,
    priority,
    page,
    totalPages,
    unreadCount,
    onFilterChange,
    onPriorityChange,
    onPageChange,
    onSelect,
    onMarkAll,
    onRetry,
}: NotificationListProps) {
    const tabClass = (active: boolean) =>
        `rounded-md px-3 py-1.5 text-sm font-medium ${active ? "bg-gray-900 text-white" : "text-gray-700 hover:bg-gray-100"}`;

    return (
        <section aria-label="Notifications list" className="rounded-lg border border-gray-200 bg-white">
            <div className="flex items-center justify-between border-b border-gray-200 px-4 py-3">
                <div role="tablist" aria-label="Filter notifications" className="flex gap-2">
                    <button type="button" role="tab" aria-selected={filter === "all"} className={tabClass(filter === "all")} onClick={() => onFilterChange("all")}>
                        All
                    </button>
                    <button type="button" role="tab" aria-selected={filter === "unread"} className={tabClass(filter === "unread")} onClick={() => onFilterChange("unread")}>
                        Unread ({unreadCount})
                    </button>
                </div>
                <label className="flex items-center gap-2 text-sm text-gray-700">
                    Priority
                    <select
                        value={priority ?? ""}
                        onChange={(event) => onPriorityChange((event.target.value || undefined) as Priority | undefined)}
                        className="rounded-md border border-gray-300 px-2 py-1"
                    >
                        <option value="">All</option>
                        <option value="HIGH">High</option>
                        <option value="MEDIUM">Medium</option>
                        <option value="LOW">Low</option>
                    </select>
                </label>
                <button
                    type="button"
                    data-testid="mark-all-read"
                    onClick={onMarkAll}
                    disabled={unreadCount === 0}
                    className="text-sm font-medium text-blue-700 hover:underline disabled:cursor-not-allowed disabled:text-gray-400 disabled:no-underline"
                >
                    Mark all read
                </button>
            </div>

            {loading ? (
                <p className="px-4 py-10 text-center text-sm text-gray-500">Loading notifications...</p>
            ) : error ? (
                <div role="alert" className="px-4 py-10 text-center text-sm">
                    <p className="text-red-700">{error}</p>
                    <button type="button" onClick={onRetry} className="mt-2 font-medium text-blue-700 hover:underline">
                        Retry
                    </button>
                </div>
            ) : items.length === 0 ? (
                <div className="px-4 py-10 text-center">
                    <p className="font-medium text-gray-900">You&apos;re all caught up</p>
                    <p className="text-sm text-gray-500">
                        {filter === "unread" ? "No unread notifications." : priority ? "Nothing at this priority." : "No notifications yet."}
                    </p>
                </div>
            ) : (
                <ul className="divide-y divide-gray-100">
                    {items.map((n) => (
                        <NotificationItem key={n.notificationId} notification={n} onSelect={onSelect} />
                    ))}
                </ul>
            )}

            {totalPages > 1 && (
                <nav aria-label="Pagination" className="flex items-center justify-between border-t border-gray-200 px-4 py-3 text-sm">
                    <button type="button" onClick={() => onPageChange(page - 1)} disabled={page === 0} className="font-medium text-blue-700 disabled:text-gray-400">
                        Previous
                    </button>
                    <span className="text-gray-600">
                        Page {page + 1} of {totalPages}
                    </span>
                    <button type="button" onClick={() => onPageChange(page + 1)} disabled={page >= totalPages - 1} className="font-medium text-blue-700 disabled:text-gray-400">
                        Next
                    </button>
                </nav>
            )}
        </section>
    );
}
