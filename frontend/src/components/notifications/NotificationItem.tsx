import Link from "next/link";

import type { Notification, NotificationType, Priority } from "@/types/notification";

// Short label above each notification
const TYPE_LABELS: Record<NotificationType, string> = {
    ENROLMENT_CREATED: "Enrolment",
    ATTEMPT_GRADED: "Assessment",
    COURSE_PUBLISHED: "Course",
    COURSE_COMPLETED: "Completion",
    REVIEW_MODERATED: "Review",
    SYSTEM: "Announcement",
};

// Badge text and colours
const PRIORITY_STYLES: Record<Priority, { label: string; className: string; bar: string }> = {
    HIGH: { label: "High", className: "bg-danger-soft text-danger", bar: "bg-danger" },
    MEDIUM: { label: "Medium", className: "bg-warning-soft text-warning", bar: "bg-primary" },
    LOW: { label: "Low", className: "bg-surface-subtle text-muted", bar: "bg-primary" },
};

// Title from M5 feedback bridge
const FEEDBACK_TITLE = "Your trainer asked for feedback";

/** Page in another module */
export function notificationLink(notification: Notification): { href: string; label: string } | null {
    if (notification.notificationType === "REVIEW_MODERATED") return { href: "/reviews", label: "Open my reviews" };
    if (notification.title === FEEDBACK_TITLE) return { href: "/reviews#feedback-requests", label: "Give feedback" };
    if (notification.notificationType === "COURSE_PUBLISHED") return { href: "/courses", label: "Browse courses" };
    // M4 results live under enrolments
    if (notification.notificationType === "ATTEMPT_GRADED" || notification.notificationType === "COURSE_COMPLETED") {
        return { href: "/enrolments", label: "Open my enrolments" };
    }
    return null;
}

/** Turns dates into relative text */
export function timeAgo(isoDate: string, now: number = Date.now()): string {
    const minutes = Math.floor((now - new Date(isoDate).getTime()) / 60000);
    if (minutes < 1) return "just now";
    if (minutes < 60) return `${minutes} min ago`;
    const hours = Math.floor(minutes / 60);
    if (hours < 24) return `${hours} h ago`;
    return `${Math.floor(hours / 24)} d ago`;
}

interface NotificationItemProps {
    notification: Notification;
    onSelect: (notificationId: number) => void;
    onOpen?: () => void;
    compact?: boolean;
}
export default function NotificationItem({ notification, onSelect, onOpen, compact = false }: NotificationItemProps) {
    const unread = !notification.isRead;
    const priority = PRIORITY_STYLES[notification.priority];
    const link = notificationLink(notification);

    return (
        <li data-testid="notification-item" data-unread={unread} data-priority={notification.priority}>
            <button
                type="button"
                onClick={() => onSelect(notification.notificationId)}
                className={`relative flex w-full flex-col gap-1 whitespace-normal py-3 pl-5 pr-4 text-left font-normal transition-colors hover:bg-surface-subtle ${
                    compact ? "" : "sm:py-4"}`}
            >
                <span aria-hidden="true" className={`absolute inset-y-2 left-0 w-1 rounded-r ${unread ? priority.bar : "bg-transparent"}`} />
                <span className="flex items-center justify-between gap-3 text-xs text-muted">
                    <span className="flex items-center gap-2">
                        {TYPE_LABELS[notification.notificationType]}
                        <span className={`rounded-full px-2 py-0.5 font-semibold ${priority.className}`}>
                            {priority.label}
                            <span className="sr-only"> priority</span>
                        </span>
                    </span>
                    <time dateTime={notification.createdAt} className="shrink-0 tabular-nums">{timeAgo(notification.createdAt)}</time>
                </span>
                <span className={`block text-sm ${unread ? "font-semibold text-text" : "text-text-secondary"}`}>
                    {notification.title}
                    {unread && <span className="sr-only"> (unread)</span>}
                </span>
                <span className={`block text-sm leading-snug text-muted ${compact ? "line-clamp-2" : ""}`}>{notification.message}</span>
            </button>
            {link && (
                <Link
                    href={link.href}
                    onClick={() => {
                        onSelect(notification.notificationId);
                        onOpen?.();
                    }}
                    className="-mt-1 mb-3 ml-5 inline-block text-sm font-medium text-primary no-underline hover:underline"
                >
                    {link.label}
                </Link>
            )}
        </li>
    );
}
