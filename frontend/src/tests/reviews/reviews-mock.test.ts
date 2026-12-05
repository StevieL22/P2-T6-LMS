import { beforeEach, describe, expect, test } from "@jest/globals";

import * as mock from "@/services/mocks/reviews.mock";

const { DEMO_VIEWERS, MockApiError } = mock;

function expectError(call: () => unknown, status: number, code: string) {
    try {
        call();
    } catch (error) {
        expect(error).toBeInstanceOf(MockApiError);
        expect((error as InstanceType<typeof MockApiError>).status).toBe(status);
        expect((error as InstanceType<typeof MockApiError>).code).toBe(code);
        return;
    }
    throw new Error(`expected ${status} ${code}`);
}

const good = { rating: 4, comment: "Really useful course" };

beforeEach(() => {
    window.sessionStorage.clear();
    mock.resetReviewMocks();
    mock.setMockViewer(DEMO_VIEWERS.LEARNER);
});

describe("mock backend: learner rules (same codes as the API)", () => {
    test("creates a PENDING review for a completed enrolment", () => {
        const review = mock.mockCreateReview(9201, { rating: 4, comment: "  Really useful course  " });
        expect(review).toMatchObject({ status: "PENDING", courseName: "Java Fundamentals", comment: "Really useful course", reviewerName: "Leo L." });
        expect(mock.getMockViewer().userId).toBe(9004);
        expect(review).not.toHaveProperty("active");
    });

    test("blocks duplicates, not completed, not owner, missing enrolment and wrong role", () => {
        mock.mockCreateReview(9201, good);
        expectError(() => mock.mockCreateReview(9201, good), 409, "DUPLICATE_REVIEW");
        expectError(() => mock.mockCreateReview(9202, good), 403, "ENROLMENT_NOT_COMPLETED");
        expectError(() => mock.mockCreateReview(9204, good), 403, "NOT_ENROLMENT_OWNER");
        expectError(() => mock.mockCreateReview(1, good), 404, "ENROLMENT_NOT_FOUND");
        mock.setMockViewer(DEMO_VIEWERS.ADMIN);
        expectError(() => mock.mockCreateReview(9201, good), 403, "ACCESS_DENIED");
    });

    test("validates rating and comment", () => {
        expectError(() => mock.mockCreateReview(9201, { rating: 0, comment: "Long enough text" }), 400, "INVALID_RATING");
        expectError(() => mock.mockCreateReview(9201, { rating: 2.5, comment: "Long enough text" }), 400, "INVALID_RATING");
        expectError(() => mock.mockCreateReview(9201, { rating: 3, comment: " short " }), 400, "INVALID_COMMENT");
    });

    test("edit goes back to PENDING; delete is soft and the row is reused", () => {
        const review = mock.mockCreateReview(9201, good);
        mock.setMockViewer(DEMO_VIEWERS.ADMIN);
        mock.mockRejectReview(review.reviewId, "Please stay on topic");
        mock.setMockViewer(DEMO_VIEWERS.LEARNER);
        expect(mock.mockMyReviews()[0]).toMatchObject({ status: "REJECTED", rejectionReason: "Please stay on topic" });
        const edited = mock.mockUpdateReview(review.reviewId, { rating: 2, comment: "Second try, on topic" });
        expect(edited).toMatchObject({ status: "PENDING", rejectionReason: null, rating: 2 });
        mock.mockDeleteReview(review.reviewId);
        expect(mock.mockMyReviews()).toEqual([]);
        expectError(() => mock.mockUpdateReview(review.reviewId, good), 404, "REVIEW_NOT_FOUND");
        expect(mock.mockCreateReview(9201, good).reviewId).toBe(review.reviewId);
    });

    test("only the owner edits; trainers cannot delete; admins can", () => {
        expectError(() => mock.mockUpdateReview(1001, good), 403, "NOT_REVIEW_OWNER");
        mock.setMockViewer(DEMO_VIEWERS.TRAINER);
        expectError(() => mock.mockDeleteReview(1001), 403, "ACCESS_DENIED");
        mock.setMockViewer(DEMO_VIEWERS.ADMIN);
        mock.mockDeleteReview(1001);
        expect(mock.mockRatingSummary(9101).reviewCount).toBe(0);
    });

    test("eligible list: completed first with trainer, in-progress last and not reviewable", () => {
        mock.mockCreateReview(9203, good);
        const list = mock.mockEligibleEnrolments();
        expect(list.map((e) => [e.courseName, e.trainerName, e.enrolmentStatus, e.canReview, e.reviewStatus])).toEqual([
            ["React Basics", "Omar O.", "COMPLETED", false, "PENDING"],
            ["Java Fundamentals", "Tara T.", "COMPLETED", true, null],
            ["Spring Boot APIs", "Tara T.", "ACTIVE", false, null],
        ]);
        mock.setMockViewer(DEMO_VIEWERS.TRAINER);
        expectError(() => mock.mockEligibleEnrolments(), 403, "ACCESS_DENIED");
        expectError(() => mock.mockMyReviews(), 403, "ACCESS_DENIED");
    });
});

describe("mock backend: public, admin and trainer", () => {
    test("summary and approved list update after approval", () => {
        expect(mock.mockRatingSummary(9101)).toEqual({
            courseId: 9101, courseName: "Java Fundamentals", averageRating: 5, reviewCount: 1,
            ratingCounts: { "5": 1, "4": 0, "3": 0, "2": 0, "1": 0 },
        });
        mock.setMockViewer(DEMO_VIEWERS.ADMIN);
        mock.mockApproveReview(1002);
        expect(mock.mockRatingSummary(9101).averageRating).toBe(4);
        expect(mock.mockCourseReviews(9101, "lowest").content.map((r) => r.rating)).toEqual([3, 5]);
        expect(mock.mockCourseReviews(9101, "highest").content.map((r) => r.rating)).toEqual([5, 3]);
        expect(mock.mockCourseReviews(9101).content[0].rating).toBe(3);
        expect(mock.mockCourseReviews(9101, "newest", 1, 1)).toMatchObject({ page: 1, totalPages: 2, totalElements: 2 });
        expect(mock.mockRatingSummary(9102)).toMatchObject({ averageRating: 0, reviewCount: 0 });
    });

    test("bad course, sort and page", () => {
        expectError(() => mock.mockRatingSummary(1), 404, "COURSE_NOT_FOUND");
        expectError(() => mock.mockCourseReviews(9101, "random" as never), 400, "INVALID_SORT");
        expectError(() => mock.mockCourseReviews(9101, "newest", -1, 5), 400, "INVALID_PAGE");
        expectError(() => mock.mockCourseReviews(9101, "newest", 0, 51), 400, "INVALID_PAGE");
    });

    test("moderation queue, stats and transitions", () => {
        expectError(() => mock.mockModerationQueue(), 403, "ACCESS_DENIED");
        mock.setMockViewer(DEMO_VIEWERS.ADMIN);
        expect(mock.mockModerationQueue().content.map((r) => r.reviewId)).toEqual([1002, 1003, 1004]);
        expect(mock.mockModerationQueue("ALL").totalElements).toBe(4);
        expect(mock.mockModerationQueue("APPROVED").totalElements).toBe(1);
        expectError(() => mock.mockModerationQueue("NOPE"), 400, "INVALID_STATUS");
        expect(mock.mockModerationStats()).toEqual({ pending: 3, approved: 1, rejected: 0, total: 4 });
        expectError(() => mock.mockRejectReview(1004, "no"), 400, "INVALID_REASON");
        mock.mockRejectReview(1004, "Advertising is not allowed");
        expectError(() => mock.mockApproveReview(1004), 409, "INVALID_STATUS_TRANSITION");
        expectError(() => mock.mockApproveReview(9999), 404, "REVIEW_NOT_FOUND");
        expect(mock.mockModerationStats()).toEqual({ pending: 2, approved: 1, rejected: 1, total: 4 });
    });

    test("trainer sees only own courses; admin sees all", () => {
        mock.setMockViewer(DEMO_VIEWERS.TRAINER);
        expect(mock.mockTrainerCourses().map((c) => c.courseName)).toEqual(["Java Fundamentals", "Spring Boot APIs"]);
        expect(mock.mockTrainerCourseFeedback(9101).summary.reviewCount).toBe(1);
        expectError(() => mock.mockTrainerCourseFeedback(9103), 403, "NOT_COURSE_TRAINER");
        expectError(() => mock.mockTrainerCourseFeedback(1), 404, "COURSE_NOT_FOUND");
        mock.setMockViewer(DEMO_VIEWERS.ADMIN);
        expect(mock.mockTrainerCourses()).toHaveLength(3);
        mock.setMockViewer(DEMO_VIEWERS.LEARNER);
        expectError(() => mock.mockTrainerCourses(), 403, "ACCESS_DENIED");
    });
});

describe("mock state in sessionStorage", () => {
    test("survives a reload of the module state and can be reset", () => {
        mock.mockCreateReview(9201, good);
        expect(window.sessionStorage.getItem(mock.MOCK_STORAGE_KEY)).toContain("Really useful course");
        jest.isolateModules(() => {
            // eslint-disable-next-line @typescript-eslint/no-require-imports
            const fresh = require("@/services/mocks/reviews.mock") as typeof mock;
            fresh.setMockViewer(DEMO_VIEWERS.LEARNER);
            expect(fresh.mockMyReviews()).toHaveLength(1);
        });
        mock.resetReviewMocks();
        expect(window.sessionStorage.getItem(mock.MOCK_STORAGE_KEY)).toBeNull();
        expect(mock.mockMyReviews()).toHaveLength(0);
    });

    test("broken or blocked storage falls back to the seed / memory", () => {
        window.sessionStorage.setItem(mock.MOCK_STORAGE_KEY, "{not json");
        jest.isolateModules(() => {
            // eslint-disable-next-line @typescript-eslint/no-require-imports
            const fresh = require("@/services/mocks/reviews.mock") as typeof mock;
            expect(fresh.mockRatingSummary(9101).reviewCount).toBe(1);
        });
        const spy = jest.spyOn(Storage.prototype, "setItem").mockImplementation(() => { throw new Error("full"); });
        const remove = jest.spyOn(Storage.prototype, "removeItem").mockImplementation(() => { throw new Error("blocked"); });
        expect(() => mock.mockCreateReview(9201, good)).not.toThrow();
        expect(() => mock.resetReviewMocks()).not.toThrow();
        spy.mockRestore();
        remove.mockRestore();
    });
});
