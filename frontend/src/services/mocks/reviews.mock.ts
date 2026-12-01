import type { CreateReviewRequest, RatingSummary, Review, ReviewPage } from "@/types/review";
import { MAX_RATING, MIN_RATING } from "@/types/review";

// In-memory stand-in for the M5 API so the UI can be built and demoed
// before the backend endpoints are merged. Applies the same rules as
// ReviewService on the backend.

export const DEMO_LEARNER_ID = -1;

export interface MockEnrollment {
    enrollmentId: number;
    userId: number;
    courseId: number;
    courseTitle: string;
    completed: boolean;
}

export const MOCK_COURSES = [
    { courseId: 1, title: "Java Fundamentals" },
    { courseId: 2, title: "Spring Boot REST APIs" },
    { courseId: 3, title: "React with Next.js" },
];

const SEED_ENROLLMENTS: MockEnrollment[] = [
    // The demo learner: two completed courses (one already reviewed), one in progress
    { enrollmentId: 101, userId: DEMO_LEARNER_ID, courseId: 1, courseTitle: "Java Fundamentals", completed: true },
    { enrollmentId: 102, userId: DEMO_LEARNER_ID, courseId: 2, courseTitle: "Spring Boot REST APIs", completed: true },
    { enrollmentId: 103, userId: DEMO_LEARNER_ID, courseId: 3, courseTitle: "React with Next.js", completed: false },
    // Other learners
    { enrollmentId: 201, userId: 11, courseId: 1, courseTitle: "Java Fundamentals", completed: true },
    { enrollmentId: 202, userId: 12, courseId: 1, courseTitle: "Java Fundamentals", completed: true },
    { enrollmentId: 203, userId: 13, courseId: 1, courseTitle: "Java Fundamentals", completed: true },
    { enrollmentId: 204, userId: 14, courseId: 2, courseTitle: "Spring Boot REST APIs", completed: true },
    { enrollmentId: 205, userId: 15, courseId: 2, courseTitle: "Spring Boot REST APIs", completed: true },
    { enrollmentId: 206, userId: 16, courseId: 3, courseTitle: "React with Next.js", completed: true },
    { enrollmentId: 207, userId: 17, courseId: 3, courseTitle: "React with Next.js", completed: true },
    { enrollmentId: 208, userId: 18, courseId: 2, courseTitle: "Spring Boot REST APIs", completed: true },
    { enrollmentId: 209, userId: 19, courseId: 3, courseTitle: "React with Next.js", completed: true },
    { enrollmentId: 210, userId: 20, courseId: 1, courseTitle: "Java Fundamentals", completed: true },
];

function seedReview(
    reviewId: number,
    enrollmentId: number,
    rating: number,
    comment: string | null,
    status: Review["status"],
    daysAgo: number,
): Review {
    const date = new Date(Date.UTC(2026, 10, 30) - daysAgo * 86_400_000).toISOString();
    return { reviewId, enrollmentId, rating, comment, status, createdAt: date, updatedAt: date };
}

const SEED_REVIEWS: Review[] = [
    seedReview(1, 101, 5, "Clear explanations and great practice exercises.", "APPROVED", 9),
    seedReview(2, 201, 4, "Solid intro. The OOP section could use more examples.", "APPROVED", 8),
    seedReview(3, 202, 5, "Exactly what I needed before starting Spring.", "APPROVED", 7),
    seedReview(4, 203, 3, "Good content but the pace was fast for beginners.", "APPROVED", 6),
    seedReview(5, 204, 4, "Loved building the REST API project.", "APPROVED", 5),
    seedReview(6, 205, 2, "Security module was confusing.", "APPROVED", 5),
    seedReview(7, 206, 5, "Best course here. App Router finally makes sense.", "APPROVED", 4),
    seedReview(8, 207, 4, null, "APPROVED", 3),
    seedReview(9, 208, 1, "BUY CHEAP COURSES AT spam-site.example", "REJECTED", 2),
    seedReview(10, 209, 4, "Really helpful testing chapter.", "PENDING", 1),
    seedReview(11, 210, 3, "Waiting for moderation.", "PENDING", 0),
];

let enrollments: MockEnrollment[] = [];
let reviews: Review[] = [];
let nextReviewId = 0;

export function resetReviewMocks(): void {
    enrollments = SEED_ENROLLMENTS.map((e) => ({ ...e }));
    reviews = SEED_REVIEWS.map((r) => ({ ...r }));
    nextReviewId = Math.max(...reviews.map((r) => r.reviewId)) + 1;
}

resetReviewMocks();

/** Error carrying the HTTP status the real API would return */
export class MockApiError extends Error {
    constructor(public readonly status: number, message: string) {
        super(message);
        this.name = "MockApiError";
    }
}

function courseOf(review: Review): number | undefined {
    return enrollments.find((e) => e.enrollmentId === review.enrollmentId)?.courseId;
}

function checkRating(rating: number): void {
    if (!Number.isInteger(rating) || rating < MIN_RATING || rating > MAX_RATING) {
        throw new MockApiError(400, "rating must be between 1 and 5");
    }
}

function clean(comment?: string | null): string | null {
    const trimmed = comment?.trim();
    return trimmed ? trimmed : null;
}

function page(items: Review[], pageNumber: number, size: number): ReviewPage {
    const start = pageNumber * size;
    return {
        content: items.slice(start, start + size),
        totalElements: items.length,
        totalPages: Math.max(1, Math.ceil(items.length / size)),
        number: pageNumber,
        size,
    };
}

export function mockEnrollmentsFor(userId: number): MockEnrollment[] {
    return enrollments.filter((e) => e.userId === userId);
}

export function mockReviewForEnrollment(enrollmentId: number): Review | undefined {
    return reviews.find((r) => r.enrollmentId === enrollmentId);
}

export function mockCreateReview(requesterId: number, request: CreateReviewRequest): Review {
    const enrollment = enrollments.find((e) => e.enrollmentId === request.enrollmentId);
    if (!enrollment) {
        throw new MockApiError(404, `Enrollment ${request.enrollmentId} not found`);
    }
    if (enrollment.userId !== requesterId) {
        throw new MockApiError(403, "You can only review your own enrollments");
    }
    if (!enrollment.completed) {
        throw new MockApiError(403, "You can review a course only after completing it");
    }
    if (reviews.some((r) => r.enrollmentId === request.enrollmentId)) {
        throw new MockApiError(409, "This enrollment has already been reviewed");
    }
    checkRating(request.rating);

    const now = new Date().toISOString();
    const review: Review = {
        reviewId: nextReviewId++,
        enrollmentId: request.enrollmentId,
        rating: request.rating,
        comment: clean(request.comment),
        status: "PENDING",
        createdAt: now,
        updatedAt: now,
    };
    reviews.push(review);
    return { ...review };
}

export function mockApprovedReviews(courseId: number, pageNumber = 0, size = 5): ReviewPage {
    const approved = reviews
        .filter((r) => r.status === "APPROVED" && courseOf(r) === courseId)
        .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
    return page(approved, pageNumber, size);
}

export function mockRatingSummary(courseId: number): RatingSummary {
    const approved = reviews.filter((r) => r.status === "APPROVED" && courseOf(r) === courseId);
    const total = approved.reduce((sum, r) => sum + r.rating, 0);
    const average = approved.length ? Math.round((total / approved.length) * 10) / 10 : 0;
    return { courseId, averageRating: average, reviewCount: approved.length };
}
