"use client";

import { useState } from "react";
import type { SyntheticEvent } from "react";

import { reviewUi } from "@/components/reviews/review-ui";
import { useReviewSession } from "@/components/reviews/ReviewSession";
import { useAuth } from "@/contexts/AuthContext";
import { getApiErrorMessage } from "@/lib/api-error";
import { login as loginRequest } from "@/services/auth-service";

/**
 * Sign-in card shown on review pages when nobody is signed in. It reuses M1's login API
 * (auth-service.login) and M1's AuthContext.login, so the JWT is M1's; it just keeps the user on
 * the review page instead of sending them to their dashboard.
 */
export default function ReviewSignIn({ reason }: { reason?: string }) {
    const { login } = useAuth();
    const { frontendDemoLogin, signOut } = useReviewSession();
    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [error, setError] = useState<string | null>(null);
    const [busy, setBusy] = useState(false);

    async function handleSubmit(event: SyntheticEvent<HTMLFormElement>) {
        event.preventDefault();
        if (!email.trim() || !password) {
            setError("Enter your email and password.");
            return;
        }
        setBusy(true);
        setError(null);
        try {
            await login(await loginRequest({ email: email.trim(), password }));
        } catch (e) {
            setError(getApiErrorMessage(e, "Unable to sign in."));
        } finally {
            setBusy(false);
        }
    }

    return (
        <section className={`${reviewUi.card} mx-auto max-w-md`} aria-label="Sign in">
            <h2 className={reviewUi.sectionTitle}>Sign in to continue</h2>
            <p className={`${reviewUi.muted} mt-1`}>{reason ?? "Reviews are linked to your account."}</p>
            {frontendDemoLogin && (
                <p className="mt-3 rounded-lg bg-amber-50 px-3 py-2 text-sm text-amber-900">
                    You are using a front-end demo account without a token. Sign in with a real account to use reviews.{" "}
                    <button type="button" className={reviewUi.link} onClick={signOut}>Sign out of the demo account</button>
                </p>
            )}
            <form onSubmit={handleSubmit} noValidate className="mt-4 space-y-3">
                <div>
                    <label htmlFor="review-signin-email" className="mb-1 block text-sm font-semibold">Email</label>
                    <input id="review-signin-email" type="email" autoComplete="email" className={reviewUi.input}
                           value={email} onChange={(e) => setEmail(e.target.value)} />
                </div>
                <div>
                    <label htmlFor="review-signin-password" className="mb-1 block text-sm font-semibold">Password</label>
                    <input id="review-signin-password" type="password" autoComplete="current-password" className={reviewUi.input}
                           value={password} onChange={(e) => setPassword(e.target.value)} />
                </div>
                {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
                <button type="submit" className={`${reviewUi.primaryButton} w-full`} disabled={busy}>
                    {busy ? "Signing in..." : "Sign in"}
                </button>
            </form>
        </section>
    );
}
