import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { act, renderHook } from "@testing-library/react";

import {
    DEV_COURSES,
    DEV_USERS,
    authHeaders,
    getCurrentUser,
    setAuthToken,
    setViewAs,
    subscribe,
    useCurrentUser,
} from "@/services/assessment-session";

// The ONE file that knows "who is logged in" during development. When the Identity module's
// login is merged, only this file changes.

beforeEach(() => {
    localStorage.clear();
    setViewAs("TRAINER");
    setAuthToken(null);
});

describe("dev session (View as: Trainer | Learner)", () => {
    test("dev users match the backend test users", () => {
        expect(DEV_USERS.TRAINER).toEqual({ userId: 5, role: "TRAINER" });
        expect(DEV_USERS.LEARNER).toEqual({ userId: 7, role: "LEARNER" });
    });

    test("starts as the trainer", () => {
        localStorage.clear();
        expect(getCurrentUser()).toEqual(DEV_USERS.TRAINER);
    });

    test("switching to learner changes the current user and is remembered", () => {
        setViewAs("LEARNER");

        expect(getCurrentUser()).toEqual(DEV_USERS.LEARNER);
        expect(localStorage.getItem("assessment.viewAs")).toBe("LEARNER");
    });

    test("an unknown stored value falls back to trainer", () => {
        localStorage.setItem("assessment.viewAs", "HACKER");
        expect(getCurrentUser()).toEqual(DEV_USERS.TRAINER);
    });

    test("listeners are told when the view changes, until they unsubscribe", () => {
        const calls: string[] = [];
        const unsubscribe = subscribe(() => calls.push(getCurrentUser().role));

        setViewAs("LEARNER");
        unsubscribe();
        setViewAs("TRAINER");

        expect(calls).toEqual(["LEARNER"]);
    });

    test("useCurrentUser re-renders when the view changes", () => {
        const { result } = renderHook(() => useCurrentUser());
        expect(result.current.role).toBe("TRAINER");

        act(() => setViewAs("LEARNER"));

        expect(result.current).toEqual(DEV_USERS.LEARNER);
    });

    test("has dev courses to pick from", () => {
        expect(DEV_COURSES.map((c) => c.courseId)).toEqual([1, 2, 3]);
    });
});

describe("auth header for the real API", () => {
    test("no token means no Authorization header", () => {
        expect(authHeaders()).toEqual({});
    });

    test("a stored token is sent as a Bearer token", () => {
        setAuthToken("abc.def.ghi");
        expect(authHeaders()).toEqual({ Authorization: "Bearer abc.def.ghi" });

        setAuthToken(null);
        expect(authHeaders()).toEqual({});
    });
});
