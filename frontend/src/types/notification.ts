export type NotificationType = 
| "ENROLMENT_CREATED"
| "ATTEMPT_GRADED"
| "COURSE_PUBLISHED"
| "COURSE_COMPLETED"
| "REVIEW_MODERATED"
| "SYSTEM";

export interface Notification {
    notificationId: number;
    recipientId: number;
    title: string;
    message: string;
    notificationType: NotificationType;
    isRead: boolean;
    readAt: string | null;
    createdAt: string;
}

export interface Page<T> {
    content: T[];
    page: number;
    size: number;
    totalElements: number;
    totalPages: number;
}

export interface UnreadCountResponse {
    count: number;
}
