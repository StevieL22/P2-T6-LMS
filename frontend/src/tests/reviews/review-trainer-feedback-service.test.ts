import { beforeEach, describe, expect, test } from "@jest/globals";
import { AxiosError, AxiosHeaders } from "axios";
import type { AxiosResponse } from "axios";

import api from "@/services/api";
import { DEMO_VIEWERS, setMockViewer } from "@/services/mocks/reviews.mock";
import { resetTrainerFeedbackMocks } from "@/services/mocks/review-trainer-feedback.mock";
import { getReviewErrorMessage } from "@/services/review-service";
import * as service from "@/services/review-trainer-feedback-service";

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn(), put: jest.fn(), patch: jest.fn(), delete: jest.fn() },
}));

const mockedApi = api as unknown as Record<"get" | "post", jest.Mock>;
const BASE = "/api/v1/trainer-feedback";
const ANSWER = { overall: 5, clarity: 4, pace: null, helpfulness: null, engagement: 3, comment: "Good" };

function axiosError(status: number, data?: unknown): AxiosError {
    const error = new AxiosError("failed");
    error.response = { status, data, statusText: "", headers: {}, config: { headers: new AxiosHeaders() } } as AxiosResponse;
    return error;
}

beforeEach(() => {
    jest.clearAllMocks();
    mockedApi.get.mockResolvedValue({ data: "ok" } as never);
    mockedApi.post.mockResolvedValue({ data: "ok" } as never);
});

describe("trainer feedback service - real API mode", () => {
    beforeEach(() => { process.env.NEXT_PUBLIC_USE_MOCKS = "false"; });

    test("trainer calls", async () => {
        await expect(service.getTrainerFeedbackCourses()).resolves.toBe("ok");
        expect(mockedApi.get).toHaveBeenCalledWith(`${BASE}/trainer/courses`);
        await service.getMyTeachingFeedback();
        expect(mockedApi.get).toHaveBeenCalledWith(`${BASE}/trainer/requests`);
        await service.requestTeachingFeedback({ courseId: 9101, message: "Hi", closesAt: null });
        expect(mockedApi.post).toHaveBeenCalledWith(`${BASE}/trainer/requests`, { courseId: 9101, message: "Hi", closesAt: null });
        await service.closeFeedbackRequest(9302);
        expect(mockedApi.post).toHaveBeenCalledWith(`${BASE}/trainer/requests/9302/close`);
        await service.getTeachingFeedbackResults(9301);
        expect(mockedApi.get).toHaveBeenCalledWith(`${BASE}/trainer/requests/9301/results`);
    });

    test("learner calls", async () => {
        await service.getMyFeedbackRequests();
        expect(mockedApi.get).toHaveBeenCalledWith(`${BASE}/learner/requests`);
        await service.submitTeachingFeedback(9302, ANSWER);
        expect(mockedApi.post).toHaveBeenCalledWith(`${BASE}/learner/requests/9302/responses`, ANSWER);
    });

    test("admin calls send only the filters that are set", async () => {
        await service.getTrainerInsights({ courseId: 9101, from: "2026-11-01", to: "", flaggedOnly: true });
        expect(mockedApi.get).toHaveBeenCalledWith(`${BASE}/admin/insights`,
            { params: { courseId: 9101, from: "2026-11-01", flaggedOnly: true } });
        await service.getTrainerInsights();
        expect(mockedApi.get).toHaveBeenCalledWith(`${BASE}/admin/insights`, { params: {} });
        await service.getTrainerInsightDetail(9003, { to: "2026-12-31" });
        expect(mockedApi.get).toHaveBeenCalledWith(`${BASE}/admin/trainers/9003`, { params: { to: "2026-12-31" } });
    });

    test("backend error codes get friendly messages", () => {
        expect(getReviewErrorMessage(axiosError(409, { code: "FEEDBACK_REQUEST_ALREADY_OPEN" })))
            .toBe("This course already has an open feedback request.");
        expect(getReviewErrorMessage(axiosError(409, { code: "DUPLICATE_FEEDBACK" }))).toBe("You have already answered this feedback request.");
        expect(getReviewErrorMessage(axiosError(409, { code: "FEEDBACK_REQUEST_CLOSED" }))).toBe("This feedback request is closed.");
        expect(getReviewErrorMessage(axiosError(403, { code: "NOT_ENROLLED_IN_COURSE" })))
            .toBe("Only learners of this course can answer this request.");
        expect(getReviewErrorMessage(axiosError(403, { code: "NOT_REQUEST_OWNER" }))).toBe("You can only see your own feedback requests.");
    });
});

describe("trainer feedback service - mock mode", () => {
    beforeEach(() => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "true";
        window.sessionStorage.clear();
        resetTrainerFeedbackMocks();
    });

    test("every call goes to the mock, never to the network", async () => {
        setMockViewer(DEMO_VIEWERS.TRAINER);
        expect(await service.getTrainerFeedbackCourses()).toHaveLength(2);
        expect(await service.getMyTeachingFeedback()).toHaveLength(2);
        expect((await service.getTeachingFeedbackResults(9301)).responseCount).toBe(4);
        expect((await service.requestTeachingFeedback({ courseId: 9102 })).status).toBe("OPEN");
        expect((await service.closeFeedbackRequest(9302)).status).toBe("CLOSED");

        setMockViewer(DEMO_VIEWERS.LEARNER);
        const open = await service.getMyFeedbackRequests();
        expect(open.map((r) => r.courseName)).toEqual(["Spring Boot APIs"]);
        expect((await service.submitTeachingFeedback(open[0].requestId, ANSWER)).message).toMatch(/anonymous/);

        setMockViewer(DEMO_VIEWERS.ADMIN);
        expect(await service.getTrainerInsights()).toHaveLength(2);
        expect((await service.getTrainerInsightDetail(9002)).requests).toHaveLength(3);
        await expect(service.getTrainerInsightDetail(1)).rejects.toMatchObject({ code: "TRAINER_NOT_FOUND" });
        expect(mockedApi.get).not.toHaveBeenCalled();
        expect(mockedApi.post).not.toHaveBeenCalled();
    });
});
