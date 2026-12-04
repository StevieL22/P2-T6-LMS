import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { AxiosError, AxiosHeaders } from "axios";
import type { AxiosResponse } from "axios";

import api from "@/services/api";
import {
    changeAssessmentStatus,
    createAssessment,
    deleteAssessment,
    getAssessment,
    getAssessmentAttempts,
    getAttempt,
    getMyAttempts,
    isMockMode,
    listCourseAssessments,
    startAttempt,
    submitAttempt,
    toApiError,
    updateDraft,
    updateSettings,
} from "@/services/assessment-service";
import { setAuthToken, setViewAs } from "@/services/assessment-session";
import { MockApiError, resetAssessmentMocks } from "@/services/mocks/assessments.mock";
import type { CreateAssessmentRequest } from "@/types/assessment";

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn(), put: jest.fn(), patch: jest.fn(), delete: jest.fn() },
}));

const mockedApi = jest.mocked(api);
const AUTH = { headers: { Authorization: "Bearer test.token" } };

const REQUEST: CreateAssessmentRequest = {
    title: "Quiz",
    description: null,
    passingScore: 50,
    maxAttempts: 1,
    timeLimitMinutes: null,
    dueAt: null,
    questions: [{ prompt: "Q", type: "SINGLE_CHOICE", points: 1, options: [
        { text: "A", correct: true }, { text: "B", correct: false }] }],
};

function axiosError(status?: number, data?: unknown): AxiosError {
    const response = status
        ? ({ status, data, statusText: "", headers: {}, config: { headers: new AxiosHeaders() } } as AxiosResponse)
        : undefined;
    return new AxiosError("Request failed", "ERR", undefined, undefined, response);
}

beforeEach(() => {
    jest.clearAllMocks();
    localStorage.clear();
    resetAssessmentMocks();
});

describe("against the real API (paths must match the backend controllers exactly)", () => {
    beforeEach(() => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        setAuthToken("test.token");
        mockedApi.get.mockResolvedValue({ data: "GOT" });
        mockedApi.post.mockResolvedValue({ data: "POSTED" });
        mockedApi.put.mockResolvedValue({ data: "PUT" });
        mockedApi.patch.mockResolvedValue({ data: "PATCHED" });
        mockedApi.delete.mockResolvedValue({ data: "" });
    });

    test("is not mock mode", () => {
        expect(isMockMode()).toBe(false);
    });

    test("list a course's quizzes", async () => {
        await expect(listCourseAssessments(1)).resolves.toBe("GOT");
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/courses/1/assessments", AUTH);
    });

    test("get one quiz", async () => {
        await getAssessment(50);
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/assessments/50", AUTH);
    });

    test("create", async () => {
        await expect(createAssessment(1, REQUEST)).resolves.toBe("POSTED");
        expect(mockedApi.post).toHaveBeenCalledWith("/api/v1/courses/1/assessments", REQUEST, AUTH);
    });

    test("edit a draft (PUT)", async () => {
        await updateDraft(50, REQUEST);
        expect(mockedApi.put).toHaveBeenCalledWith("/api/v1/assessments/50", REQUEST, AUTH);
    });

    test("settings (PATCH)", async () => {
        const settings = { maxAttempts: 3, timeLimitMinutes: 10, dueAt: null };
        await updateSettings(50, settings);
        expect(mockedApi.patch).toHaveBeenCalledWith("/api/v1/assessments/50/settings", settings, AUTH);
    });

    test.each(["publish", "close", "reopen", "archive"] as const)("%s (PATCH, no body)", async (action) => {
        await expect(changeAssessmentStatus(50, action)).resolves.toBe("PATCHED");
        expect(mockedApi.patch).toHaveBeenCalledWith(`/api/v1/assessments/50/${action}`, null, AUTH);
    });

    test("soft delete", async () => {
        await deleteAssessment(50);
        expect(mockedApi.delete).toHaveBeenCalledWith("/api/v1/assessments/50", AUTH);
    });

    test("start an attempt", async () => {
        await startAttempt(50);
        expect(mockedApi.post).toHaveBeenCalledWith("/api/v1/assessments/50/attempts", null, AUTH);
    });

    test("submit answers", async () => {
        const body = { answers: [{ questionId: 10, selectedOptionId: 20 }] };
        await submitAttempt(900, body);
        expect(mockedApi.post).toHaveBeenCalledWith("/api/v1/attempts/900/submit", body, AUTH);
    });

    test("my attempts, one attempt, and the trainer's paged list", async () => {
        await getMyAttempts(50);
        await getAttempt(900);
        await getAssessmentAttempts(50, 2, 10);

        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/assessments/50/attempts/me", AUTH);
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/attempts/900", AUTH);
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/assessments/50/attempts",
            { ...AUTH, params: { page: 2, size: 10 } });
    });

    test("without a token no Authorization header is sent", async () => {
        setAuthToken(null);
        await getAssessment(50);
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/assessments/50", { headers: {} });
    });
});

describe("in mock mode", () => {
    beforeEach(() => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    });

    test("uses the in-memory mock as the current dev user, never the API", async () => {
        setViewAs("TRAINER");
        expect(await listCourseAssessments(1)).toHaveLength(5);

        setViewAs("LEARNER");
        expect(await listCourseAssessments(1)).toHaveLength(3);
        const started = await startAttempt(101);
        const result = await submitAttempt(started.attemptId, { answers: [] });
        expect(result.status).toBe("SUBMITTED");
        expect(await getMyAttempts(101)).toHaveLength(1);
        expect(await getAttempt(started.attemptId)).toMatchObject({ attemptId: started.attemptId });

        expect(mockedApi.get).not.toHaveBeenCalled();
        expect(mockedApi.post).not.toHaveBeenCalled();
    });

    test("trainer actions work end to end", async () => {
        setViewAs("TRAINER");
        const created = await createAssessment(1, REQUEST);
        await updateDraft(created.id, { ...REQUEST, title: "Quiz v2" });
        await updateSettings(created.id, { maxAttempts: 2, timeLimitMinutes: 5, dueAt: null });
        expect((await changeAssessmentStatus(created.id, "publish")).status).toBe("PUBLISHED");
        expect((await getAssessment(created.id)).title).toBe("Quiz v2");
        expect((await getAssessmentAttempts(101, 0, 20)).totalElements).toBe(2);
        await deleteAssessment(created.id);
        await expect(getAssessment(created.id)).rejects.toMatchObject({ status: 404 });
    });

    test("mock errors come back as rejected promises", async () => {
        setViewAs("LEARNER");
        await expect(startAttempt(105)).rejects.toMatchObject({ code: "MAX_ATTEMPTS_REACHED" });
    });
});

describe("toApiError: every failure becomes my ApiError shape", () => {
    test("the backend's ApiError body is used as it is", () => {
        const body = {
            timestamp: "2026-12-03T10:00:00Z", status: 409, code: "MAX_ATTEMPTS_REACHED",
            message: "You have used all 3 attempt(s) for this assessment.", path: "/api/v1/assessments/50/attempts",
            fieldErrors: [], traceId: "abc-123",
        };
        expect(toApiError(axiosError(409, body))).toEqual(body);
    });

    test("mock errors keep their status, code, message and field errors", () => {
        const error = new MockApiError(400, "VALIDATION_FAILED", "The request has invalid fields.",
            [{ field: "title", message: "must not be blank" }]);
        expect(toApiError(error)).toMatchObject({
            status: 400, code: "VALIDATION_FAILED", message: "The request has invalid fields.",
            fieldErrors: [{ field: "title", message: "must not be blank" }],
        });
    });

    test("no response means the server could not be reached", () => {
        expect(toApiError(axiosError())).toMatchObject({ status: 0, code: "NETWORK_ERROR",
            message: expect.stringMatching(/Unable to connect/) });
    });

    test.each([
        [401, /sign in/i],
        [403, /permission/i],
        [404, /not found/i],
        [500, /Something went wrong/],
    ])("a %i without a body gets a friendly message", (status, message) => {
        expect(toApiError(axiosError(status as number, "<html>"))).toMatchObject({ status, message: expect.stringMatching(message) });
    });

    test("anything else is a generic error", () => {
        expect(toApiError(new Error("boom"))).toMatchObject({ status: 0, code: "UNKNOWN_ERROR",
            message: "Something went wrong. Please try again.", fieldErrors: [] });
    });
});
