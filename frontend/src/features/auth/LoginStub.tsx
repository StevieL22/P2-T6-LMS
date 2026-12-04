"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { useRoles, useToken } from "@/hooks/useAuth";
import { ErrorAlert } from "@/components/m4/Ui";
import type { M4ApiError } from "@/services/m4Errors";
import {
  isDemoLoginEnabled,
  isMockMode,
  isTokenExpired,
  requestDemoToken,
  setToken,
  toM4ApiError,
  type Role,
} from "@/services/m4Api";

/** Users created by backend/docs/demo/m4-demo-seed.sql. */
const DEMO_USERS: { label: string; userId: number; roles: Role[] }[] = [
  { label: "Learner (user 9002)", userId: 9002, roles: ["LEARNER"] },
  { label: "Trainer (user 9001, owns course 9001)", userId: 9001, roles: ["TRAINER"] },
  { label: "Admin (user 9003)", userId: 9003, roles: ["ADMIN"] },
  { label: "Second learner (user 9004)", userId: 9004, roles: ["LEARNER"] },
];

/**
 * Placeholder sign-in until M1 ships the real login page.
 * Paste a JWT (from M1's login endpoint) and it is stored where the M4 service reads it.
 * With the backend's m4demo profile, the demo buttons fetch a token instead.
 */
export function LoginStub() {
  const [text, setText] = useState("");
  const [error, setError] = useState<M4ApiError | null>(null);
  const token = useToken();
  const roles = useRoles();
  const expired = token ? isTokenExpired(token) : false;

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setToken(text.trim() || null);
    setText("");
  }

  async function demoSignIn(userId: number, demoRoles: Role[]) {
    setError(null);
    try {
      await requestDemoToken(userId, demoRoles);
    } catch (err) {
      setError(toM4ApiError(err));
    }
  }

  return (
    <main>
      <h1 className="mb-2 text-2xl font-bold">Sign in (placeholder)</h1>
      <p>The real login page belongs to M1. Paste a JWT bearer token to use the M4 screens.</p>
      {isMockMode() && <p><strong>Demo mode is on:</strong> no token is needed.</p>}
      <p>
        Status: {!token ? "not signed in" : expired ? "token expired, sign in again" : "token saved"}
        {roles.length > 0 && ` · roles: ${roles.join(", ")}`}
      </p>
      {isDemoLoginEnabled() && (
        <section className="my-4 rounded-md border border-amber-300 bg-amber-50 p-3" aria-label="Demo sign-in">
          <p className="mb-2 text-sm">
            <strong>Demo sign-in (dev only).</strong> Needs the backend running with the <code>m4demo</code> profile.
          </p>
          <div className="flex flex-wrap gap-2">
            {DEMO_USERS.map((u) => (
              <button key={u.userId} type="button" className="border border-gray-500 bg-white px-3 py-1 text-sm"
                onClick={() => demoSignIn(u.userId, u.roles)}>
                {u.label}
              </button>
            ))}
          </div>
        </section>
      )}
      {error && <ErrorAlert error={error} />}
      <form onSubmit={handleSubmit} className="my-4 space-y-2">
        <label htmlFor="token">JWT token</label>
        <br />
        <textarea id="token" rows={4} cols={60} className="block border border-gray-400 bg-white p-2 font-mono text-xs" value={text} onChange={(e) => setText(e.target.value)} />
        <br />
        <button type="submit" className="border border-gray-500 bg-white px-3 py-1">Save token</button>{" "}
        {token && <button type="button" className="border border-gray-500 bg-white px-3 py-1" onClick={() => setToken(null)}>Sign out</button>}
      </form>
      <p><Link className="text-blue-700 underline" href="/enrolments">Go to My enrolments</Link></p>
    </main>
  );
}
