import type { Notification, NotificationType, Priority } from "@/types/notification";

const DEMO_USER_ID = -1;
const PASS_MARK = 70; // percent needed to pass

// values a notification can mention
interface NotificationVars {
    course?: string;
    score?: number;
    maxScore?: number;
    attemptsLeft?: number;
    text?: string; //  text for system announcements
}

const TEMPLATES: Record<NotificationType, (v: NotificationVars) => { title: string; message: string }> = {
    ENROLMENT_CREATED: ({ course }) => ({
        title: "Enrolment confirmed",
        message: `You are now enrolled in ${course}.`,
    }),
    ATTEMPT_GRADED: ({ course, score = 0, maxScore = 1, attemptsLeft = 0 }) => {
        const grade = Math.round((score / maxScore) * 100);
        const passed = grade >= PASS_MARK;

        return {
            title: passed ? "Quiz passed" : "Quiz not passed",
            message: passed
                ? `You passed ${course} with ${grade}% (${score}/${maxScore}).`
                : `You failed ${course} with ${grade}% (${score}/${maxScore}). ${attemptsLeft} attempts left.`,
        };
    },
    COURSE_PUBLISHED: ({ course }) => ({
        title: "New course available",
        message: `${course} has just been published.`,}),
    COURSE_COMPLETED: ({ course }) => ({
        title: "Course completed",
        message: `Congratulations! You completed ${course}.`,}),
    REVIEW_MODERATED: ({ course }) => ({
        title: "Review published",
        message: `Your review of ${course} was approved.`,}),
    SYSTEM: ({ text = "" }) => ({
        title: "Announcement",
        message: text,}),
};

// Same defaults as the backend
const DEFAULT_PRIORITY: Record<NotificationType, Priority> = {
    ENROLMENT_CREATED: "MEDIUM",
    ATTEMPT_GRADED: "MEDIUM",
    COURSE_PUBLISHED: "LOW",
    COURSE_COMPLETED: "MEDIUM",
    REVIEW_MODERATED: "LOW",
    SYSTEM: "MEDIUM",
};

// Last try failure is HIGH
function priorityFor(type: NotificationType, vars: NotificationVars): Priority {
    const { score = 0, maxScore = 1, attemptsLeft = 0 } = vars;
    const failed = type === "ATTEMPT_GRADED" && (score / maxScore) * 100 < PASS_MARK;
    return failed && attemptsLeft <= 1 ? "HIGH" : DEFAULT_PRIORITY[type];
}

function hoursAgo(hours: number): string {
    return new Date(Date.now() - hours * 60 * 60 * 1000).toISOString();
}

function makeNotification(
    id: number,
    type: NotificationType,
    vars: NotificationVars,
    ageInHours: number,
    isRead: boolean,
): 
Notification {
    const { title, message } = TEMPLATES[type](vars);
    return {
        notificationId: id,
        recipientId: DEMO_USER_ID,
        title,
        message,
        notificationType: type,
        priority: priorityFor(type, vars),
        isRead,
        readAt: isRead ? hoursAgo(ageInHours - 1) : null,
        createdAt: hoursAgo(ageInHours),
    };
}
// notifications
// Argument order for makeNotification
export const MOCK_NOTIFICATIONS: Notification[] = [
    makeNotification(1, "ENROLMENT_CREATED", { course: "Java Fundamentals" }, 0.1, false),
    makeNotification(2, "ATTEMPT_GRADED", { course: "Java Fundamentals", score: 8, maxScore: 10 }, 1, false),
    makeNotification(3, "COURSE_PUBLISHED", { course: "Spring Boot Essentials" }, 3, false),
    makeNotification(4, "COURSE_COMPLETED", { course: "SQL Basics" }, 6, false),
    makeNotification(5, "REVIEW_MODERATED", { course: "SQL Basics" }, 12, false),
    makeNotification(6, "ATTEMPT_GRADED", { course: "React with TypeScript", score: 5, maxScore: 10, attemptsLeft: 1 }, 20, false),
    makeNotification(7, "ENROLMENT_CREATED", { course: "React with TypeScript" }, 32, true),
    makeNotification(8, "SYSTEM", { text: "The LMS will be down Saturday 10 PM to 11 PM." }, 48, true),
    makeNotification(9, "COURSE_PUBLISHED", { course: "Docker for Developers" }, 72, true),
    makeNotification(10, "ATTEMPT_GRADED", { course: "SQL Basics", score: 9, maxScore: 10 }, 96, true),
    makeNotification(11, "ENROLMENT_CREATED", { course: "SQL Basics" }, 144, true),
    makeNotification(12, "SYSTEM", { text: "Welcome to Team 6 LMS! Browse the catalogue to get started." }, 168, true),
];