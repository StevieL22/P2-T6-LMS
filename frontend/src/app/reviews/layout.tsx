import type { ReactNode } from "react";

import ReviewShell from "@/components/reviews/ReviewShell";
import { ReviewSessionProvider } from "@/components/reviews/ReviewSession";

/** Every /reviews page: who is signed in (M1 login, or View-as in mock mode) + the review frame. */
export default function ReviewsLayout({ children }: { children: ReactNode }) {
    return (
        <ReviewSessionProvider>
            <ReviewShell>{children}</ReviewShell>
        </ReviewSessionProvider>
    );
}
