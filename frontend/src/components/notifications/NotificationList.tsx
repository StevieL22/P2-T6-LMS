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
        `rounded-full px-3.5 py-1.5 text-sm font-medium transition-colors ${active ? "bg-primary text-white" : "text-text-secondary hover:bg-primary-soft hover:text-primary"}`;

    return (
        <section aria-label="Notifications list" className="ui-card">
            <div className="flex flex-wrap items-center gap-x-4 gap-y-3 border-b border-border px-5 py-3">
                <div role="tablist" aria-label="Filter notifications" className="flex gap-1 rounded-full bg-surface-subtle p-1">
                    <button type="button" role="tab" aria-selected={filter === "all"} className={tabClass(filter === "all")} onClick={() => onFilterChange("all")}>
                        All
                    </button>
                    <button type="button" role="tab" aria-selected={filter === "unread"} className={tabClass(filter === "unread")} onClick={() => onFilterChange("unread")}>
                        Unread <span className="tabular-nums">({unreadCount})</span>
                    </button>
                </div>
                <label className="ml-auto flex items-center gap-2 text-sm text-muted">
                    Priority
                    <select
                        value={priority ?? ""}
                        onChange={(event) => onPriorityChange((event.target.value || undefined) as Priority | undefined)}
                        className="form-control min-h-8 w-auto px-2 py-1 text-sm"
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
                    className="text-sm font-medium text-primary hover:underline disabled:cursor-not-allowed disabled:text-muted disabled:no-underline"
                >
                    Mark all read
                </button>
            </div>

            {loading ? (
                <p className="px-5 py-12 text-center text-sm text-muted">Loading notifications...</p>
            ) : error ? (
                <div role="alert" className="px-5 py-12 text-center text-sm">
                    <p className="text-danger">{error}</p>
                    <button type="button" onClick={onRetry} className="mt-2 font-medium text-primary hover:underline">
                        Retry
                    </button>
                </div>
            ) : items.length === 0 ? (
                <div className="px-5 py-12 text-center">
                    <p className="font-medium text-text">You&apos;re all caught up</p>
                    <p className="text-sm text-muted">
                        {filter === "unread" ? "No unread notifications." : priority ? "Nothing at this priority." : "No notifications yet."}
                    </p>
                </div>
            ) : (
                <ul className="divide-y divide-border">
                    {items.map((n) => (
                        <NotificationItem key={n.notificationId} notification={n} onSelect={onSelect} />
                    ))}
                </ul>
            )}

            {totalPages > 1 && (
                <nav aria-label="Pagination" className="flex items-center justify-between border-t border-border px-5 py-3 text-sm">
                    <button type="button" onClick={() => onPageChange(page - 1)} disabled={page === 0} className="font-medium text-primary disabled:text-muted">
                        Previous
                    </button>
                    <span className="tabular-nums text-muted">
                        Page {page + 1} of {totalPages}
                    </span>
                    <button type="button" onClick={() => onPageChange(page + 1)} disabled={page >= totalPages - 1} className="font-medium text-primary disabled:text-muted">
                        Next
                    </button>
                </nav>
            )}
        </section>
    );
}
