// Mock-mode backup of the M5 backend (NEXT_PUBLIC_USE_MOCKS=true): same rules, same error codes and the
// same people/courses as DOCS/m5-demo/m5-demo-seed.sql, so the demo looks identical without a backend.
// State is kept in sessionStorage (in try/catch) so it survives page changes and View-as switches.

import type { RoleName } from "@/types/auth";
import type {
    CourseFeedback,
    EligibleEnrolment,
    ModerationStats,
    PublicReview,
    RatingSummary,
    Review,
    ReviewPage,
    ReviewRequest,
    ReviewSort,
    ReviewStatus,
    ReviewViewer,
} from "@/types/review";
import {
    MAX_COMMENT_LENGTH,
    MAX_PAGE_SIZE,
    MAX_RATING,
    MAX_REASON_LENGTH,
    MIN_COMMENT_LENGTH,
    MIN_RATING,
    MIN_REASON_LENGTH,
} from "@/types/review";

/** Error thrown by the mock; same status + code as the backend's ReviewErrorResponse. */
export class MockApiError extends Error {
    constructor(
        public readonly status: number,
        public readonly code: string,
        message: string,
    ) {
        super(message);
        this.name = "MockApiError";
    }
}

export const DEMO_VIEWERS: Record<RoleName, ReviewViewer> = {
    LEARNER: { userId: 9004, role: "LEARNER", name: "Leo Learner" },
    TRAINER: { userId: 9002, role: "TRAINER", name: "Tara Trainer" },
    ADMIN: { userId: 9001, role: "ADMIN", name: "Ada Admin" },
};

interface MockCourse {
    courseId: number;
    trainerId: number;
    courseName: string;
}

interface MockEnrolment {
    enrolmentId: number;
    userId: number;
    courseId: number;
    status: "ACTIVE" | "COMPLETED" | "CANCELLED";
    completedAt: string | null;
}

interface MockReview extends Review {
    active: boolean;
}

interface MockState {
    nextId: number;
    reviews: MockReview[];
}

const NAMES: Record<number, string> = {
    9001: "Ada A.", 9002: "Tara T.", 9003: "Omar O.", 9004: "Leo L.", 9005: "Mia M.", 9006: "Noah N.",
};

export const MOCK_COURSES: MockCourse[] = [
    { courseId: 9101, trainerId: 9002, courseName: "Java Fundamentals" },
    { courseId: 9102, trainerId: 9002, courseName: "Spring Boot APIs" },
    { courseId: 9103, trainerId: 9003, courseName: "React Basics" },
];

export const MOCK_ENROLMENTS: MockEnrolment[] = [
    { enrolmentId: 9201, userId: 9004, courseId: 9101, status: "COMPLETED", completedAt: "2026-11-20T16:00:00Z" },
    { enrolmentId: 9202, userId: 9004, courseId: 9102, status: "ACTIVE", completedAt: null },
    { enrolmentId: 9203, userId: 9004, courseId: 9103, status: "COMPLETED", completedAt: "2026-11-28T16:00:00Z" },
    { enrolmentId: 9204, userId: 9005, courseId: 9101, status: "COMPLETED", completedAt: "2026-11-02T16:00:00Z" },
    { enrolmentId: 9205, userId: 9005, courseId: 9103, status: "COMPLETED", completedAt: "2026-11-10T16:00:00Z" },
    { enrolmentId: 9206, userId: 9006, courseId: 9101, status: "COMPLETED", completedAt: "2026-11-05T16:00:00Z" },
    { enrolmentId: 9207, userId: 9006, courseId: 9102, status: "COMPLETED", completedAt: "2026-11-12T16:00:00Z" },
];

function seedReview(reviewId: number, enrolmentId: number, rating: number, comment: string,
                    status: ReviewStatus, day: number): MockReview {
    const enrolment = MOCK_ENROLMENTS.find((e) => e.enrolmentId === enrolmentId) as MockEnrolment;
    const course = MOCK_COURSES.find((c) => c.courseId === enrolment.courseId) as MockCourse;
    const at = `2026-11-${String(day).padStart(2, "0")}T09:00:00Z`;
    return {
        reviewId, enrolmentId, courseId: course.courseId, courseName: course.courseName,
        learnerId: enrolment.userId, reviewerName: NAMES[enrolment.userId], rating, comment, status,
        rejectionReason: null, createdAt: at, updatedAt: at,
        moderatedAt: status === "PENDING" ? null : `2026-11-${String(day).padStart(2, "0")}T10:00:00Z`, active: true,
    };
}

function seed(): MockState {
    return {
        nextId: 1,
        reviews: [
            seedReview(1001, 9204, 5, "Clear explanations and the labs were really useful.", "APPROVED", 3),
            seedReview(1002, 9206, 3, "Solid content, but some of the videos are far too long.", "PENDING", 6),
            seedReview(1003, 9205, 4, "Hooks finally make sense, great small examples.", "PENDING", 11),
            seedReview(1004, 9207, 1, "Buy my course instead at cheap-courses dot example!!!", "PENDING", 13),
        ],
    };
}

export const MOCK_STORAGE_KEY = "m5-reviews-mock";
let state: MockState | null = null;
let viewer: ReviewViewer = DEMO_VIEWERS.LEARNER;

function storage(): Storage | null {
    try {
        return typeof window === "undefined" ? null : window.sessionStorage;
    } catch {
        return null; // storage blocked (privacy mode): keep the state in memory only
    }
}

function load(): MockState {
    if (state) return state;
    try {
        const saved = storage()?.getItem(MOCK_STORAGE_KEY);
        if (saved) {
            state = JSON.parse(saved) as MockState;
            return state;
        }
    } catch {
        // unreadable data: start again from the seed
    }
    state = seed();
    return state;
}

function save(): void {
    try {
        storage()?.setItem(MOCK_STORAGE_KEY, JSON.stringify(state));
    } catch {
        // full or blocked storage: the in-memory state still works for this page
    }
}

/** Back to the seed data (tests and the "Reset demo data" button). */
export function resetReviewMocks(): void {
    state = seed();
    try {
        storage()?.removeItem(MOCK_STORAGE_KEY);
    } catch {
        // ignore
    }
}

/** The View-as toggle tells the mock who is calling (the real API reads the JWT instead). */
export function setMockViewer(next: ReviewViewer): void {
    viewer = next;
}

export function getMockViewer(): ReviewViewer {
    return viewer;
}

// ---------- rules (same codes as the backend) ----------

function requireRole(...roles: RoleName[]): void {
    if (!roles.includes(viewer.role)) {
        throw new MockApiError(403, "ACCESS_DENIED", "Your role is not allowed to do this.");
    }
}

function checkRequest(request: ReviewRequest): ReviewRequest {
    if (!Number.isInteger(request.rating) || request.rating < MIN_RATING || request.rating > MAX_RATING) {
        throw new MockApiError(400, "INVALID_RATING", "rating must be between 1 and 5");
    }
    const comment = (request.comment ?? "").trim();
    if (comment.length < MIN_COMMENT_LENGTH || comment.length > MAX_COMMENT_LENGTH) {
        throw new MockApiError(400, "INVALID_COMMENT",
            `comment must be between ${MIN_COMMENT_LENGTH} and ${MAX_COMMENT_LENGTH} characters`);
    }
    return { rating: request.rating, comment };
}

function checkPage(page: number, size: number): void {
    if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
        throw new MockApiError(400, "INVALID_PAGE", `page must be 0 or more and size between 1 and ${MAX_PAGE_SIZE}`);
    }
}

function course(courseId: number): MockCourse {
    const found = MOCK_COURSES.find((c) => c.courseId === courseId);
    if (!found) throw new MockApiError(404, "COURSE_NOT_FOUND", `Course ${courseId} was not found.`);
    return found;
}

function activeReview(reviewId: number): MockReview {
    const found = load().reviews.find((r) => r.reviewId === reviewId && r.active);
    if (!found) throw new MockApiError(404, "REVIEW_NOT_FOUND", `Review ${reviewId} was not found.`);
    return found;
}

function toReview(review: MockReview): Review {
    const copy: Partial<MockReview> = { ...review };
    delete copy.active;
    return copy as Review;
}

function toPublic(review: MockReview): PublicReview {
    return {
        reviewId: review.reviewId, rating: review.rating, comment: review.comment,
        reviewerName: review.reviewerName, createdAt: review.createdAt, updatedAt: review.updatedAt,
    };
}

function pageOf<T>(items: T[], page: number, size: number): ReviewPage<T> {
    return {
        content: items.slice(page * size, page * size + size),
        page,
        size,
        totalElements: items.length,
        totalPages: Math.ceil(items.length / size),
    };
}

const now = () => new Date().toISOString();

// ---------- learner ----------

export function mockCreateReview(enrolmentId: number, request: ReviewRequest): Review {
    requireRole("LEARNER");
    const enrolment = MOCK_ENROLMENTS.find((e) => e.enrolmentId === enrolmentId);
    if (!enrolment) throw new MockApiError(404, "ENROLMENT_NOT_FOUND", `Enrolment ${enrolmentId} was not found.`);
    if (enrolment.userId !== viewer.userId) {
        throw new MockApiError(403, "NOT_ENROLMENT_OWNER", "You can only review your own enrolments.");
    }
    if (enrolment.status !== "COMPLETED") {
        throw new MockApiError(403, "ENROLMENT_NOT_COMPLETED", "You can review a course only after completing it.");
    }
    const valid = checkRequest(request);
    const data = load();
    const existing = data.reviews.find((r) => r.enrolmentId === enrolmentId);
    if (existing?.active) {
        throw new MockApiError(409, "DUPLICATE_REVIEW", "You have already reviewed this course.");
    }
    const c = course(enrolment.courseId);
    const at = now();
    const review: MockReview = {
        reviewId: existing ? existing.reviewId : data.nextId++,
        enrolmentId, courseId: c.courseId, courseName: c.courseName, learnerId: viewer.userId,
        reviewerName: NAMES[viewer.userId] ?? "Learner", rating: valid.rating, comment: valid.comment,
        status: "PENDING", rejectionReason: null, createdAt: at, updatedAt: at, moderatedAt: null, active: true,
    };
    data.reviews = data.reviews.filter((r) => r.enrolmentId !== enrolmentId).concat(review);
    save();
    return toReview(review);
}

function ownReview(reviewId: number): MockReview {
    const review = activeReview(reviewId);
    if (review.learnerId !== viewer.userId) {
        throw new MockApiError(403, "NOT_REVIEW_OWNER", "You can only change your own reviews.");
    }
    return review;
}

export function mockUpdateReview(reviewId: number, request: ReviewRequest): Review {
    requireRole("LEARNER");
    const review = ownReview(reviewId);
    const valid = checkRequest(request);
    Object.assign(review, {
        rating: valid.rating, comment: valid.comment, status: "PENDING",
        rejectionReason: null, moderatedAt: null, updatedAt: now(),
    });
    save();
    return toReview(review);
}

export function mockDeleteReview(reviewId: number): void {
    requireRole("LEARNER", "ADMIN");
    const review = viewer.role === "ADMIN" ? activeReview(reviewId) : ownReview(reviewId);
    review.active = false;
    save();
}

export function mockMyReviews(): Review[] {
    requireRole("LEARNER");
    return load().reviews
        .filter((r) => r.active && r.learnerId === viewer.userId)
        .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
        .map(toReview);
}

export function mockEligibleEnrolments(): EligibleEnrolment[] {
    requireRole("LEARNER");
    const completedFirst = (e: MockEnrolment) => (e.status === "COMPLETED" ? 0 : 1);
    return MOCK_ENROLMENTS
        .filter((e) => e.userId === viewer.userId && e.status !== "CANCELLED")
        .sort((a, b) => completedFirst(a) - completedFirst(b)
            || (b.completedAt ?? "").localeCompare(a.completedAt ?? ""))
        .map((e) => {
            const review = load().reviews.find((r) => r.enrolmentId === e.enrolmentId && r.active);
            const c = course(e.courseId);
            return {
                enrolmentId: e.enrolmentId, courseId: e.courseId, courseName: c.courseName,
                trainerName: NAMES[c.trainerId] ?? "Trainer", enrolmentStatus: e.status, completedAt: e.completedAt,
                canReview: e.status === "COMPLETED" && !review,
                reviewId: review?.reviewId ?? null, reviewStatus: review?.status ?? null,
            };
        });
}

// ---------- public ----------

function approvedOf(courseId: number): MockReview[] {
    return load().reviews.filter((r) => r.active && r.courseId === courseId && r.status === "APPROVED");
}

const SORTS: Record<ReviewSort, (a: MockReview, b: MockReview) => number> = {
    newest: (a, b) => b.createdAt.localeCompare(a.createdAt),
    highest: (a, b) => b.rating - a.rating || b.createdAt.localeCompare(a.createdAt),
    lowest: (a, b) => a.rating - b.rating || b.createdAt.localeCompare(a.createdAt),
};

export function mockCourseReviews(courseId: number, sort: ReviewSort = "newest", page = 0, size = 10): ReviewPage<PublicReview> {
    course(courseId);
    if (!SORTS[sort]) throw new MockApiError(400, "INVALID_SORT", "sort must be newest, highest or lowest");
    checkPage(page, size);
    return pageOf(approvedOf(courseId).sort(SORTS[sort]).map(toPublic), page, size);
}

export function mockRatingSummary(courseId: number): RatingSummary {
    const c = course(courseId);
    const approved = approvedOf(courseId);
    const ratingCounts: Record<string, number> = { "5": 0, "4": 0, "3": 0, "2": 0, "1": 0 };
    approved.forEach((r) => { ratingCounts[String(r.rating)] += 1; });
    const total = approved.reduce((sum, r) => sum + r.rating, 0);
    const average = approved.length === 0 ? 0 : Math.round((total / approved.length) * 10) / 10;
    return { courseId, courseName: c.courseName, averageRating: average, reviewCount: approved.length, ratingCounts };
}

// ---------- admin ----------

export function mockModerationQueue(status: string = "PENDING", page = 0, size = 20): ReviewPage<Review> {
    requireRole("ADMIN");
    checkPage(page, size);
    if (!["PENDING", "APPROVED", "REJECTED", "ALL"].includes(status)) {
        throw new MockApiError(400, "INVALID_STATUS", "status must be PENDING, APPROVED, REJECTED or ALL");
    }
    const rows = load().reviews
        .filter((r) => r.active && (status === "ALL" || r.status === status))
        .sort((a, b) => a.createdAt.localeCompare(b.createdAt))
        .map(toReview);
    return pageOf(rows, page, size);
}

export function mockModerationStats(): ModerationStats {
    requireRole("ADMIN");
    const active = load().reviews.filter((r) => r.active);
    const count = (s: ReviewStatus) => active.filter((r) => r.status === s).length;
    return { pending: count("PENDING"), approved: count("APPROVED"), rejected: count("REJECTED"), total: active.length };
}

function moderate(reviewId: number, status: ReviewStatus, reason: string | null): Review {
    const review = activeReview(reviewId);
    if (review.status !== "PENDING") {
        throw new MockApiError(409, "INVALID_STATUS_TRANSITION",
            `Only PENDING reviews can be moderated; this one is ${review.status}.`);
    }
    Object.assign(review, { status, rejectionReason: reason, moderatedAt: now() });
    save();
    return toReview(review);
}

export function mockApproveReview(reviewId: number): Review {
    requireRole("ADMIN");
    return moderate(reviewId, "APPROVED", null);
}

export function mockRejectReview(reviewId: number, reason: string): Review {
    requireRole("ADMIN");
    const trimmed = (reason ?? "").trim();
    if (trimmed.length < MIN_REASON_LENGTH || trimmed.length > MAX_REASON_LENGTH) {
        throw new MockApiError(400, "INVALID_REASON",
            `reason must be between ${MIN_REASON_LENGTH} and ${MAX_REASON_LENGTH} characters`);
    }
    return moderate(reviewId, "REJECTED", trimmed);
}

// ---------- trainer ----------

function trainerCourses(): MockCourse[] {
    requireRole("TRAINER", "ADMIN");
    return viewer.role === "ADMIN" ? MOCK_COURSES : MOCK_COURSES.filter((c) => c.trainerId === viewer.userId);
}

export function mockTrainerCourses(): RatingSummary[] {
    return trainerCourses().map((c) => mockRatingSummary(c.courseId));
}

export function mockTrainerCourseFeedback(courseId: number, sort: ReviewSort = "newest", page = 0, size = 10): CourseFeedback {
    const mine = trainerCourses();
    course(courseId);
    if (!mine.some((t) => t.courseId === courseId)) {
        throw new MockApiError(403, "NOT_COURSE_TRAINER", "You can only see feedback for your own courses.");
    }
    return { summary: mockRatingSummary(courseId), reviews: mockCourseReviews(courseId, sort, page, size) };
}
