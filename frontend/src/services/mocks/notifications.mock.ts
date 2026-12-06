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

// Plural aware attempts text
export function attemptsText(left: number): string {
    if (left <= 0) return "No attempts left. Please contact your trainer.";
    return `${left} attempt${left === 1 ? "" : "s"} left.`;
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
                : `You failed ${course} with ${grade}% (${score}/${maxScore}). ${attemptsText(attemptsLeft)}`,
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
// Custom title for admin and trainer
function makeCustom(id: number, type: NotificationType, priority: Priority, title: string, message: string, ageInHours: number, isRead: boolean): Notification {
    return { ...makeNotification(id, type, {}, ageInHours, isRead), priority, title, message };
}

// Names match the M5 demo seed
// Learner view of Leo Learner
export const MOCK_NOTIFICATIONS: Notification[] = [
    makeNotification(1, "ENROLMENT_CREATED", { course: "React Basics" }, 0.1, false),
    makeNotification(2, "ATTEMPT_GRADED", { course: "Java Fundamentals", score: 8, maxScore: 10 }, 1, false),
    makeNotification(3, "COURSE_PUBLISHED", { course: "React Basics" }, 3, false),
    makeNotification(4, "COURSE_COMPLETED", { course: "Java Fundamentals" }, 6, false),
    makeNotification(5, "REVIEW_MODERATED", { course: "Java Fundamentals" }, 12, false),
    makeNotification(6, "ATTEMPT_GRADED", { course: "Spring Boot APIs", score: 5, maxScore: 10, attemptsLeft: 1 }, 20, false),
    makeNotification(7, "ENROLMENT_CREATED", { course: "Spring Boot APIs" }, 32, true),
    makeNotification(8, "SYSTEM", { text: "The LMS will be down Saturday 10 PM to 11 PM." }, 48, true),
    makeNotification(9, "COURSE_PUBLISHED", { course: "Spring Boot APIs" }, 72, true),
    makeNotification(10, "ATTEMPT_GRADED", { course: "Java Fundamentals", score: 9, maxScore: 10 }, 96, true),
    makeNotification(11, "ENROLMENT_CREATED", { course: "Java Fundamentals" }, 144, true),
    makeNotification(12, "SYSTEM", { text: "Welcome to Team 6 LMS! Browse the catalogue to get started." }, 168, true),
];

// Trainer view of Tara Trainer
export const MOCK_TRAINER_NOTIFICATIONS: Notification[] = [
    makeCustom(101, "SYSTEM", "HIGH", "Learner needs help", "Ben Ng scored 45% on Module 1 Quiz with 1 attempt left.", 1, false),
    makeCustom(102, "SYSTEM", "MEDIUM", "New enrolments", "Priya Shah and Ben Ng joined Java Fundamentals this week.", 4, false),
    makeNotification(103, "COURSE_PUBLISHED", { course: "Spring Boot APIs" }, 30, true),
    makeNotification(104, "SYSTEM", { text: "The LMS will be down Saturday 10 PM to 11 PM." }, 48, true),
    makeCustom(105, "SYSTEM", "LOW", "Welcome", "Welcome to Team 6 LMS. Your courses and quizzes are under Courses.", 168, true),
];

// Admin view of Ada Admin
export const MOCK_ADMIN_NOTIFICATIONS: Notification[] = [
    makeCustom(201, "SYSTEM", "HIGH", "Reviews waiting", "3 course reviews need moderation and one looks like spam.", 0.5, false),
    makeCustom(202, "SYSTEM", "MEDIUM", "Learners at risk", "4 learners failed their latest quiz. Ben Ng has 1 attempt left.", 2, false),
    makeNotification(203, "COURSE_PUBLISHED", { course: "React Basics" }, 5, false),
    makeCustom(204, "SYSTEM", "LOW", "Draft course", "Omar Okafor saved React Advanced as a draft.", 26, true),
    makeNotification(205, "SYSTEM", { text: "The LMS will be down Saturday 10 PM to 11 PM." }, 48, true),
    makeCustom(206, "SYSTEM", "LOW", "Welcome", "Reports and announcements are under Reports.", 168, true),
];
