import { beforeEach, describe, expect, test } from "@jest/globals";
import { AxiosError, AxiosHeaders } from "axios";
import type { AxiosResponse } from "axios";

import api from "@/services/api";
import { MockApiError, resetReviewMocks, setMockViewer, DEMO_VIEWERS } from "@/services/mocks/reviews.mock";
import * as service from "@/services/review-service";

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn(), put: jest.fn(), patch: jest.fn(), delete: jest.fn() },
}));

const mockedApi = api as unknown as Record<"get" | "post" | "put" | "patch" | "delete", jest.Mock>;

function axiosError(status: number | null, data?: unknown): AxiosError {
    const error = new AxiosError("failed");
    if (status !== null) {
        error.response = { status, data, statusText: "", headers: {}, config: { headers: new AxiosHeaders() } } as AxiosResponse;
    }
    return error;
}

beforeEach(() => {
    jest.clearAllMocks();
    Object.values(mockedApi).forEach((fn) => fn.mockResolvedValue({ data: "ok" } as never));
});

describe("review service - real API mode", () => {
    beforeEach(() => { process.env.NEXT_PUBLIC_USE_MOCKS = "false"; });

    test("learner calls use the contract paths", async () => {
        await service.createReview(9201, { rating: 5, comment: "Great course overall" });
        expect(mockedApi.post).toHaveBeenCalledWith("/api/v1/enrolments/9201/reviews", { rating: 5, comment: "Great course overall" });
        await service.updateReview(7, { rating: 4, comment: "Edited comment here" });
        expect(mockedApi.put).toHaveBeenCalledWith("/api/v1/reviews/7", { rating: 4, comment: "Edited comment here" });
        await service.deleteReview(7);
        expect(mockedApi.delete).toHaveBeenCalledWith("/api/v1/reviews/7");
        await expect(service.getMyReviews()).resolves.toBe("ok");
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/reviews/me");
        await service.getEligibleEnrolments();
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/reviews/eligible");
    });

    test("public, admin and trainer calls send their parameters", async () => {
        await service.getCourseReviews(9101, "highest", 2, 5);
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/courses/9101/reviews", { params: { sort: "highest", page: 2, size: 5 } });
        await service.getCourseReviews(9101);
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/courses/9101/reviews", { params: { sort: "newest", page: 0, size: 10 } });
        await service.getRatingSummary(9101);
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/courses/9101/rating-summary");
        await service.getModerationQueue();
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/reviews/moderation", { params: { status: "PENDING", page: 0, size: 20 } });
        await service.getModerationStats();
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/reviews/moderation/stats");
        await service.approveReview(3);
        expect(mockedApi.patch).toHaveBeenCalledWith("/api/v1/reviews/3/approve");
        await service.rejectReview(3, "Off topic");
        expect(mockedApi.patch).toHaveBeenCalledWith("/api/v1/reviews/3/reject", { reason: "Off topic" });
        await service.getTrainerCourses();
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/reviews/trainer/courses");
        await service.getTrainerCourseFeedback(9101);
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/reviews/trainer/courses/9101", { params: { sort: "newest", page: 0, size: 10 } });
    });
});

describe("review service - mock mode", () => {
    beforeEach(() => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "true";
        resetReviewMocks();
        setMockViewer(DEMO_VIEWERS.LEARNER);
    });

    test("never calls the network and returns mock data", async () => {
        const eligible = await service.getEligibleEnrolments();
        expect(eligible.map((e) => e.courseName)).toEqual(["React Basics", "Java Fundamentals", "Spring Boot APIs"]);
        await service.createReview(9201, { rating: 4, comment: "Good course, nice labs" });
        expect(await service.getMyReviews()).toHaveLength(1);
        await expect(service.getModerationStats()).rejects.toBeInstanceOf(MockApiError);
        expect(mockedApi.get).not.toHaveBeenCalled();
        expect(mockedApi.post).not.toHaveBeenCalled();
    });

    test("every call is routed to the mock", async () => {
        const [mine] = await service.getMyReviews().then(async () => {
            const created = await service.createReview(9203, { rating: 5, comment: "Hooks are explained well" });
            return [created];
        });
        await service.updateReview(mine.reviewId, { rating: 3, comment: "Changed my mind a bit" });
        await service.deleteReview(mine.reviewId);
        expect((await service.getCourseReviews(9101)).totalElements).toBe(1);
        expect((await service.getRatingSummary(9101)).averageRating).toBe(5);
        setMockViewer(DEMO_VIEWERS.ADMIN);
        expect((await service.getModerationQueue()).totalElements).toBe(3);
        await service.approveReview(1002);
        await service.rejectReview(1004, "Advertising is not allowed");
        setMockViewer(DEMO_VIEWERS.TRAINER);
        expect(await service.getTrainerCourses()).toHaveLength(2);
        expect((await service.getTrainerCourseFeedback(9101)).summary.reviewCount).toBe(2);
    });
});

describe("toReviewError", () => {
    test("uses the friendly text for known codes from the mock", () => {
        expect(service.toReviewError(new MockApiError(409, "DUPLICATE_REVIEW", "x")))
            .toEqual({ status: 409, code: "DUPLICATE_REVIEW", message: "You have already reviewed this course." });
        expect(service.toReviewError(new MockApiError(400, "INVALID_COMMENT", "comment too short")).message).toBe("comment too short");
    });

    test("reads the backend error JSON", () => {
        expect(service.toReviewError(axiosError(403, { code: "NOT_COURSE_TRAINER", message: "server text" })))
            .toEqual({ status: 403, code: "NOT_COURSE_TRAINER", message: "You can only see feedback for your own courses." });
        expect(service.getReviewErrorMessage(axiosError(400, { code: "VALIDATION_FAILED", message: "rating is required" })))
            .toBe("rating is required");
        expect(service.getReviewErrorMessage(axiosError(404, {}))).toBe("We couldn't find that.");
        expect(service.getReviewErrorMessage(axiosError(418, {}))).toBe("Something went wrong. Please try again.");
    });

    test("network and unknown errors", () => {
        expect(service.toReviewError(axiosError(null)))
            .toEqual({ status: null, code: null, message: "Unable to connect to the server. Please try again later." });
        expect(service.getReviewErrorMessage(new Error("boom"))).toBe("Something went wrong. Please try again.");
    });
});
