import type { Notification, NotificationType } from "@/types/notification";

// Short label above each notification
const TYPE_LABELS: Record<NotificationType, string> = {
    ENROLMENT_CREATED: "Enrolment",
    ATTEMPT_GRADED: "Assessment",
    COURSE_PUBLISHED: "Course",
    COURSE_COMPLETED: "Completion",
    REVIEW_MODERATED: "Review",
    SYSTEM: "Announcement",
};

/** Turns date into "just now" etc */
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
}
export default function NotificationItem({ notification, onSelect }: NotificationItemProps) {
    const unread = !notification.isRead;

    return (
        <li data-testid="notification-item" data-unread={unread}>
            <button
                type="button"
                onClick={() => onSelect(notification.notificationId)}
                className={`flex w-full gap-3 px-4 py-3 text-left hover:bg-gray-50 ${unread ? "bg-blue-50" : "bg-white"}`}
            >
                <span
                    aria-hidden="true"
                    className={`mt-2 h-2 w-2 shrink-0 rounded-full ${unread ? "bg-blue-600" : "bg-transparent"}`}
                />
                <span className="min-w-0 flex-1">
                    <span className="flex items-center justify-between gap-2 text-xs text-gray-500">
                        <span>{TYPE_LABELS[notification.notificationType]}</span>
                        <time dateTime={notification.createdAt}>{timeAgo(notification.createdAt)}</time>
                    </span>
                    <span className={`block text-sm ${unread ? "font-semibold text-gray-900" : "text-gray-700"}`}>
                        {notification.title}
                        {unread && <span className="sr-only"> (unread)</span>}
                    </span>
                    <span className="block text-sm text-gray-600">{notification.message}</span>
                </span>
            </button>
        </li>
    );
}
