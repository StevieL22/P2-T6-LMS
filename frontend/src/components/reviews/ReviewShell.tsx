"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Suspense } from "react";
import type { ReactNode } from "react";

import AuthenticatedNav from "@/components/layout/AuthenticatedNav";
import { ReviewLoading } from "@/components/reviews/molecules/ReviewStates";
import { ReviewMockControls, useReviewSession } from "@/components/reviews/ReviewSession";
import type { RoleName } from "@/types/auth";

const NAV: Record<RoleName, { href: string; label: string }[]> = {
    LEARNER: [{ href: "/reviews", label: "My reviews" }],
    ADMIN: [
        { href: "/reviews/moderation", label: "Moderation" },
        { href: "/reviews/trainer", label: "All course feedback" },
        { href: "/reviews/insights", label: "Trainer insights" },
    ],
    TRAINER: [
        { href: "/reviews/trainer", label: "My course feedback" },
        { href: "/reviews/teaching", label: "My teaching feedback" },
    ],
};

/**
 * Frame of every /reviews page.
 *  - Real mode, signed in: develop's shared app header (AuthenticatedNav: brand, main links, account, Log out),
 *    imported as is, plus a small "Course Reviews" bar with the review links for the role.
 *  - Mock mode or signed out: a header with the same develop classes (app-header / app-brand), because
 *    AuthenticatedNav needs an M1 user.
 * Page width and padding come from develop's .app-content.
 */
export default function ReviewShell({ children }: { children: ReactNode }) {
    const { ready, viewer, mock, dataVersion } = useReviewSession();

    return (
        <div className="min-h-screen bg-background text-text">
            {viewer && !mock ? <AuthenticatedNav /> : (
                <header className="app-header">
                    <Link className="app-brand" href="/">Team 6 LMS</Link>
                    <span className="app-account">{mock ? "Demo mode" : "Not signed in"}</span>
                </header>
            )}
            {viewer && (
                <div className="border-b border-border bg-surface">
                    <div className="mx-auto flex max-w-[75rem] flex-wrap items-center gap-4 px-6 py-2">
                        <Link href="/reviews" className="font-bold text-primary no-underline">Course Reviews</Link>
                        <Suspense fallback={null}>
                            <ReviewNav role={viewer.role} />
                        </Suspense>
                        <span data-testid="signed-in-user" className="ml-auto text-sm text-muted">
                            <span className="font-semibold text-text">{viewer.name}</span>{" "}
                            <span className="rounded-full bg-primary-soft px-2 py-0.5 text-xs font-bold text-primary">
                                {viewer.role}
                            </span>
                        </span>
                    </div>
                </div>
            )}
            <main className="app-content space-y-6">
                {/* Rendered on the server too, but hidden and inert until React has hydrated,
                    so a click or keystroke can never land on a not-yet-interactive page. */}
                {!ready && <ReviewLoading />}
                <div inert={!ready} className={ready ? "space-y-6" : "hidden"}>
                    <ReviewMockControls />
                    <div key={`${viewer?.role ?? "none"}-${viewer?.userId ?? 0}-${dataVersion}`}>{children}</div>
                </div>
            </main>
        </div>
    );
}

/** Role links; reads the URL, so it sits in its own Suspense boundary (Next 16). */
function ReviewNav({ role }: { role: RoleName }) {
    const pathname = usePathname();
    return (
        <nav aria-label="Reviews" className="flex flex-wrap gap-1">
            {NAV[role].map((item) => (
                <Link key={item.href} href={item.href}
                      aria-current={pathname === item.href ? "page" : undefined}
                      className={`rounded-lg px-3 py-1.5 text-sm font-semibold no-underline ${pathname === item.href
                          ? "bg-primary-soft text-primary" : "text-muted hover:text-primary"}`}>
                    {item.label}
                </Link>
            ))}
        </nav>
    );
}
