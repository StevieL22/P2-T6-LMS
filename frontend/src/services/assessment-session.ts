import { useSyncExternalStore } from "react";

import type { CurrentUser } from "@/types/assessment";

// DEV-ONLY stand-in for "who is logged in" and "which courses exist".
// This is the ONE file to change when the Identity module's real login (and a course list) arrive.

export type ViewAs = "TRAINER" | "LEARNER";

/** Same ids as the backend tests: trainer 5 owns courses 1 and 2; learner 7 is enrolled in 1 and 2. */
export const DEV_USERS: Record<ViewAs, CurrentUser> = {
    TRAINER: { userId: 5, role: "TRAINER" },
    LEARNER: { userId: 7, role: "LEARNER" },
};

export const DEV_COURSES = [
    { courseId: 1, name: "Java Fundamentals" },
    { courseId: 2, name: "Spring Boot REST APIs" },
    { courseId: 3, name: "React with Next.js" },
];

const VIEW_AS_KEY = "assessment.viewAs";
const TOKEN_KEY = "assessment.devToken";

const listeners = new Set<() => void>();

function storage(): Storage | null {
    return typeof window === "undefined" ? null : window.localStorage;
}

export function getCurrentUser(): CurrentUser {
    return storage()?.getItem(VIEW_AS_KEY) === "LEARNER" ? DEV_USERS.LEARNER : DEV_USERS.TRAINER;
}

export function setViewAs(viewAs: ViewAs): void {
    storage()?.setItem(VIEW_AS_KEY, viewAs);
    listeners.forEach((listener) => listener());
}

export function subscribe(listener: () => void): () => void {
    listeners.add(listener);
    return () => {
        listeners.delete(listener);
    };
}

/** React hook: the current dev user; components re-render when "View as" changes. */
export function useCurrentUser(): CurrentUser {
    return useSyncExternalStore(subscribe, getCurrentUser, () => DEV_USERS.TRAINER);
}

/** Optional dev token for calling the real API before the login page exists. */
export function getAuthToken(): string | null {
    return storage()?.getItem(TOKEN_KEY) ?? null;
}

export function setAuthToken(token: string | null): void {
    if (token) {
        storage()?.setItem(TOKEN_KEY, token);
    } else {
        storage()?.removeItem(TOKEN_KEY);
    }
}

export function authHeaders(): Record<string, string> {
    const token = getAuthToken();
    return token ? { Authorization: `Bearer ${token}` } : {};
}
