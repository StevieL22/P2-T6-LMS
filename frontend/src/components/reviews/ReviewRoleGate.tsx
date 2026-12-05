"use client";

import Link from "next/link";
import type { ReactNode } from "react";

import { ReviewErrorBox } from "@/components/reviews/molecules/ReviewStates";
import { reviewUi } from "@/components/reviews/review-ui";
import { useReviewSession } from "@/components/reviews/ReviewSession";
import ReviewSignIn from "@/components/reviews/ReviewSignIn";
import type { RoleName } from "@/types/auth";

/**
 * Shows the page only to the given roles: signed out -> sign-in card; wrong role -> a friendly
 * message (the backend would answer 403 ACCESS_DENIED anyway; this just explains it first).
 */
export default function ReviewRoleGate({ roles, children }: { roles: RoleName[]; children: ReactNode }) {
    const { viewer } = useReviewSession();
    if (!viewer) return <ReviewSignIn />;
    if (!roles.includes(viewer.role)) {
        return (
            <ReviewErrorBox message="Your role cannot open this page.">
                <Link href="/reviews" className={reviewUi.link}>Back to my reviews page</Link>
            </ReviewErrorBox>
        );
    }
    return <>{children}</>;
}
