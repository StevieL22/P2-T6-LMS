"use client";

// Who is using the review screens - the ONE place that decides it.
//  * Real mode: the user M1 signed in (useAuth from @/contexts/AuthContext). The role comes from that login;
//    changing role means log out + log in again (new JWT). There is no role toggle.
//  * Mock mode (NEXT_PUBLIC_USE_MOCKS=true) only: a "View as Learner | Trainer | Admin" toggle and a
//    "Demo data" banner with "Reset demo data", as a backup when no backend is running.

import { createContext, useCallback, useContext, useMemo, useState, useSyncExternalStore } from "react";
import type { ReactNode } from "react";

import ReviewSegmented from "@/components/reviews/atoms/ReviewSegmented";
import { useAuth } from "@/contexts/AuthContext";
import { DEMO_VIEWERS, resetReviewMocks, setMockViewer } from "@/services/mocks/reviews.mock";
import { isMockMode } from "@/services/review-service";
import type { RoleName } from "@/types/auth";
import type { ReviewViewer } from "@/types/review";

// ---------- View-as store (mock mode only), kept in sessionStorage ----------

const VIEW_AS_KEY = "m5-reviews-view-as";
const ROLES: RoleName[] = ["LEARNER", "TRAINER", "ADMIN"];
const listeners = new Set<() => void>();

function readViewAs(): RoleName {
    try {
        const saved = window.sessionStorage.getItem(VIEW_AS_KEY) as RoleName | null;
        return saved && ROLES.includes(saved) ? saved : "LEARNER";
    } catch {
        return "LEARNER";
    }
}

function subscribe(listener: () => void) {
    listeners.add(listener);
    return () => { listeners.delete(listener); };
}

function subscribeNever() {
    return () => undefined;
}

function writeViewAs(role: RoleName) {
    try {
        window.sessionStorage.setItem(VIEW_AS_KEY, role);
    } catch {
        // storage blocked: the toggle still works until the page reloads
    }
    listeners.forEach((listener) => listener());
}

// ---------- context ----------

interface ReviewSessionValue {
    /** false during server rendering and hydration: screens wait, so no click or keystroke is lost */
    ready: boolean;
    viewer: ReviewViewer | null;
    mock: boolean;
    /** M1's front-end-only demo accounts have no JWT, so the review API cannot be called with them */
    frontendDemoLogin: boolean;
    /** bumps after "Reset demo data" so the screens reload */
    dataVersion: number;
    signOut: () => void;
    viewAs: (role: RoleName) => void;
    resetDemo: () => void;
}

const ReviewSessionContext = createContext<ReviewSessionValue | null>(null);

export function ReviewSessionProvider({ children }: { children: ReactNode }) {
    const mock = isMockMode();
    const { user, accessToken, isDemo, logout } = useAuth();
    const mockRole = useSyncExternalStore(subscribe, readViewAs, () => "LEARNER" as RoleName);
    const [dataVersion, setDataVersion] = useState(0);
    const ready = useSyncExternalStore(subscribeNever, () => true, () => false);

    let viewer: ReviewViewer | null = null;
    if (mock) {
        viewer = DEMO_VIEWERS[mockRole];
        setMockViewer(viewer);
    } else if (user && accessToken) {
        viewer = { userId: user.userId, role: user.role, name: `${user.firstName} ${user.lastName}` };
    }

    const resetDemo = useCallback(() => {
        resetReviewMocks();
        setDataVersion((v) => v + 1);
    }, []);

    const value = useMemo<ReviewSessionValue>(() => ({
        ready,
        viewer,
        mock,
        frontendDemoLogin: !mock && isDemo,
        dataVersion,
        signOut: logout,
        viewAs: writeViewAs,
        resetDemo,
    }), [ready, viewer?.userId, viewer?.role, viewer?.name, mock, isDemo, dataVersion, logout, resetDemo]); // eslint-disable-line react-hooks/exhaustive-deps

    return <ReviewSessionContext.Provider value={value}>{children}</ReviewSessionContext.Provider>;
}

export function useReviewSession(): ReviewSessionValue {
    const value = useContext(ReviewSessionContext);
    if (!value) throw new Error("useReviewSession must be used inside ReviewSessionProvider (app/reviews/layout.tsx).");
    return value;
}

// ---------- mock-mode controls ----------

const VIEW_AS_OPTIONS = ROLES.map((role) => ({ value: role, label: role.charAt(0) + role.slice(1).toLowerCase() }));

/** Mock mode only: "Demo data" banner, View-as toggle and "Reset demo data". Renders nothing in real mode. */
export function ReviewMockControls() {
    const { mock, viewer, viewAs, resetDemo } = useReviewSession();
    if (!mock || !viewer) return null;
    return (
        <div className="flex flex-wrap items-center gap-3 rounded-xl border border-amber-200 bg-amber-50 px-4 py-2 text-sm text-amber-900">
            <span className="rounded-full bg-amber-200 px-2 py-0.5 text-xs font-bold uppercase tracking-wide">Demo data</span>
            <span>Mock mode - nothing is sent to the server.</span>
            <span className="ml-auto flex flex-wrap items-center gap-2">
                <span className="font-medium">View as</span>
                <ReviewSegmented label="View as" options={VIEW_AS_OPTIONS} value={viewer.role} onChange={viewAs} />
                <button type="button" onClick={resetDemo}
                        className="rounded-lg border border-amber-300 bg-white px-3 py-1.5 font-semibold hover:bg-amber-100">
                    Reset demo data
                </button>
            </span>
        </div>
    );
}
