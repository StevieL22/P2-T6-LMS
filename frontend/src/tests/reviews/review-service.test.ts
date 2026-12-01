import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { AxiosError, AxiosHeaders } from "axios";
import type { AxiosResponse } from "axios";

import api from "@/services/api";
import {
    DEMO_LEARNER_ID,
    MockApiError,
    mockApprovedReviews,
    mockCreateReview,
    mockEnrollmentsFor,
    mockRatingSummary,
    mockReviewForEnrollment,
    resetReviewMocks,
} from "@/services/mocks/reviews.mock";
import {
    createReview,
    getCourseReviews,
    getRatingSummary,
    getReviewErrorMessage,
    isMockMode,
} from "@/services/review-service";

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn() },
}));

const mockedApi = jest.mocked(api);

function axiosError(status?: number, data?: unknown): AxiosError {
    const response = status
        ? ({ status, data, statusText: "", headers: {}, config: { headers: new AxiosHeaders() } } as AxiosResponse)
        : undefined;
    return new AxiosError("Request failed", "ERR", undefined, undefined, response);
}

beforeEach(() => {
    resetReviewMocks();
    jest.clearAllMocks();
});

describe("review mock rules (mirror the backend ReviewService)", () => {
    test("a learner can review a completed course and it starts PENDING", () => {
        const review = mockCreateReview(DEMO_LEARNER_ID, { enrollmentId: 102, rating: 5, comment: "  Nice  " });
        expect(review.status).toBe("PENDING");
        expect(review.comment).toBe("Nice");
        expect(mockReviewForEnrollment(102)?.reviewId).toBe(review.reviewId);
    });

    test("blank comments are stored as null", () => {
        expect(mockCreateReview(DEMO_LEARNER_ID, { enrollmentId: 102, rating: 3, comment: "   " }).comment).toBeNull();
    });

    test.each([
        ["unknown enrolment", 999, DEMO_LEARNER_ID, 5, 404],
        ["someone else's enrolment", 201, DEMO_LEARNER_ID, 5, 403],
        ["unfinished course", 103, DEMO_LEARNER_ID, 5, 403],
        ["already reviewed", 101, DEMO_LEARNER_ID, 5, 409],
        ["rating too high", 102, DEMO_LEARNER_ID, 6, 400],
        ["rating not a whole number", 102, DEMO_LEARNER_ID, 2.5, 400],
    ])("rejects %s", (_label, enrollmentId, userId, rating, status) => {
        expect(() => mockCreateReview(userId, { enrollmentId, rating })).toThrow(
            expect.objectContaining({ status }),
        );
    });

    test("only approved reviews are listed and summarised", () => {
        const page = mockApprovedReviews(2);
        expect(page.content.every((r) => r.status === "APPROVED")).toBe(true);
        expect(page.totalElements).toBe(2);
        expect(mockRatingSummary(2)).toEqual({ courseId: 2, averageRating: 3, reviewCount: 2 });
    });

    test("pagination splits results", () => {
        const page = mockApprovedReviews(1, 1, 2);
        expect(page.content).toHaveLength(2);
        expect(page.number).toBe(1);
        expect(page.totalPages).toBe(2);
    });

    test("a course with no approved reviews averages zero", () => {
        expect(mockRatingSummary(42)).toEqual({ courseId: 42, averageRating: 0, reviewCount: 0 });
        expect(mockApprovedReviews(42).totalPages).toBe(1);
    });

    test("finds the demo learner's enrolments", () => {
        expect(mockEnrollmentsFor(DEMO_LEARNER_ID).map((e) => e.enrollmentId)).toEqual([101, 102, 103]);
    });
});

describe("review-service in mock mode", () => {
    beforeEach(() => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    });

    test("uses the mock instead of the API", async () => {
        expect(isMockMode()).toBe(true);
        await createReview({ enrollmentId: 102, rating: 4 }, DEMO_LEARNER_ID);
        expect((await getCourseReviews(1)).totalElements).toBe(4);
        expect((await getRatingSummary(1)).reviewCount).toBe(4);
        expect(mockedApi.get).not.toHaveBeenCalled();
        expect(mockedApi.post).not.toHaveBeenCalled();
    });
});

describe("review-service against the API", () => {
    beforeEach(() => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
    });

    test("POSTs a new review", async () => {
        mockedApi.post.mockResolvedValue({ data: { reviewId: 9 } });
        await expect(createReview({ enrollmentId: 5, rating: 4 }, 1)).resolves.toEqual({ reviewId: 9 });
        expect(mockedApi.post).toHaveBeenCalledWith("/api/v1/reviews", { enrollmentId: 5, rating: 4 });
    });

    test("GETs course reviews with paging params", async () => {
        mockedApi.get.mockResolvedValue({ data: { content: [] } });
        await getCourseReviews(3, 1, 10);
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/reviews", { params: { courseId: 3, page: 1, size: 10 } });
    });

    test("GETs the rating summary", async () => {
        mockedApi.get.mockResolvedValue({ data: { courseId: 3, averageRating: 4, reviewCount: 1 } });
        await expect(getRatingSummary(3)).resolves.toEqual({ courseId: 3, averageRating: 4, reviewCount: 1 });
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/reviews/summary", { params: { courseId: 3 } });
    });
});

describe("getReviewErrorMessage", () => {
    test("uses the mock error message", () => {
        expect(getReviewErrorMessage(new MockApiError(409, "Already reviewed"))).toBe("Already reviewed");
    });

    test("falls back to a status message when a mock error has no text", () => {
        expect(getReviewErrorMessage(new MockApiError(403, ""))).toMatch(/after completing/);
    });

    test("prefers the backend's message", () => {
        expect(getReviewErrorMessage(axiosError(409, { message: "Duplicate review" }))).toBe("Duplicate review");
    });

    test("uses a friendly message for known statuses", () => {
        expect(getReviewErrorMessage(axiosError(401, {}))).toBe("Please sign in to leave a review.");
    });

    test("handles network failures", () => {
        expect(getReviewErrorMessage(axiosError())).toMatch(/Unable to connect/);
    });

    test("falls back for unknown errors", () => {
        expect(getReviewErrorMessage(axiosError(500, {}))).toBe("Something went wrong. Please try again.");
        expect(getReviewErrorMessage(new Error("boom"))).toBe("Something went wrong. Please try again.");
    });
});
