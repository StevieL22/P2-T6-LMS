"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { Suspense } from "react";
import type { ReactNode } from "react";

import { ReviewLoading } from "@/components/reviews/molecules/ReviewStates";
import { reviewUi } from "@/components/reviews/review-ui";
import { ReviewMockControls, useReviewSession } from "@/components/reviews/ReviewSession";
import type { RoleName } from "@/types/auth";

const NAV: Record<RoleName, { href: string; label: string }[]> = {
    LEARNER: [{ href: "/reviews", label: "My reviews" }],
    ADMIN: [{ href: "/reviews/moderation", label: "Moderation" }, { href: "/reviews/trainer", label: "All course feedback" }],
    TRAINER: [{ href: "/reviews/trainer", label: "My course feedback" }],
};

/** Frame of every /reviews page: title, role navigation, who is signed in, Log out (or mock controls). */
export default function ReviewShell({ children }: { children: ReactNode }) {
    const { ready, viewer, mock, signOut, dataVersion } = useReviewSession();
    const router = useRouter();

    function handleSignOut() {
        signOut();
        router.push("/reviews");
    }

    return (
        <div className="min-h-screen bg-[#f4f6fb] text-[#20283a]">
            <header className="border-b border-[#dfe4ed] bg-white">
                <div className="mx-auto flex max-w-5xl flex-wrap items-center gap-4 px-6 py-4">
                    <Link href="/reviews" className="text-lg font-bold text-[#172554]">Course Reviews</Link>
                    {viewer && (
                        <Suspense fallback={null}>
                            <ReviewNav role={viewer.role} />
                        </Suspense>
                    )}
                    {viewer && (
                        <div className="ml-auto flex items-center gap-3 text-sm">
                            <span data-testid="signed-in-user">
                                <span className="font-semibold">{viewer.name}</span>{" "}
                                <span className="rounded-full bg-[#e8edf8] px-2 py-0.5 text-xs font-bold text-[#243b73]">
                                    {viewer.role}
                                </span>
                            </span>
                            {!mock && (
                                <button type="button" className={reviewUi.secondaryButton} onClick={handleSignOut}>Log out</button>
                            )}
                        </div>
                    )}
                </div>
            </header>
            <main className="mx-auto max-w-5xl space-y-6 px-6 py-8">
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
        <nav aria-label="Reviews" className="flex gap-1">
            {NAV[role].map((item) => (
                <Link key={item.href} href={item.href}
                      aria-current={pathname === item.href ? "page" : undefined}
                      className={`rounded-lg px-3 py-1.5 text-sm font-semibold ${pathname === item.href
                          ? "bg-[#e8edf8] text-[#243b73]" : "text-[#6d7688] hover:text-[#243b73]"}`}>
                    {item.label}
                </Link>
            ))}
        </nav>
    );
}
