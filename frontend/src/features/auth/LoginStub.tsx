"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { useRoles, useToken } from "@/hooks/useAuth";
import { ErrorAlert } from "@/components/m4/Ui";
import type { M4ApiError } from "@/services/m4Errors";
import { M4ApiError as ApiError } from "@/services/m4Errors";
import {
  isDemoLoginEnabled,
  isMockMode,
  isTokenExpired,
  parseRole,
  requestDemoToken,
  setToken,
  signInAsRole,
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

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    const value = text.trim();
    const role = parseRole(value);
    if (role) {
      // A role name: switch the demo role (sample data) or fetch that role's demo token (live).
      if (!isMockMode() && !isDemoLoginEnabled()) {
        setError(new ApiError(400, "Role names only work in demo mode. Paste a JWT from M1's login instead."));
        return;
      }
      try {
        await signInAsRole(role);
        setText("");
      } catch (err) {
        setError(toM4ApiError(err));
      }
      return;
    }
    if (isMockMode()) {
      setError(new ApiError(400, "In sample-data mode, type LEARNER, TRAINER or ADMIN."));
      return;
    }
    setToken(value || null);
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
      <p>The real login page belongs to M1. For the demo, type a role (LEARNER, TRAINER or ADMIN) or paste a JWT.</p>
      {isMockMode() ? (
        <p>
          <strong>Sample-data mode.</strong> Signed in as <strong>{roles[0] ?? "ADMIN"}</strong> (ADMIN is the default).
        </p>
      ) : (
        <p>
          Status: {!token ? "not signed in" : expired ? "token expired, sign in again" : "token saved"}
          {roles.length > 0 && ` · roles: ${roles.join(", ")}`}
        </p>
      )}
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
      {isMockMode() && (
        <div className="my-4 flex flex-wrap gap-2" aria-label="Pick a role">
          {(["ADMIN", "TRAINER", "LEARNER"] as Role[]).map((r) => (
            <button key={r} type="button" aria-pressed={roles.includes(r)}
              className={`border px-3 py-1 text-sm ${roles.includes(r) ? "border-slate-900 bg-slate-900 text-white" : "border-gray-500 bg-white"}`}
              onClick={() => signInAsRole(r)}>
              {r}
            </button>
          ))}
        </div>
      )}
      {error && <ErrorAlert error={error} />}
      <form onSubmit={handleSubmit} className="my-4 space-y-2">
        <label htmlFor="token">Role or JWT token</label>
        <br />
        <textarea id="token" rows={4} cols={60} placeholder="LEARNER, TRAINER, ADMIN, or a JWT" className="block border border-gray-400 bg-white p-2 font-mono text-xs" value={text} onChange={(e) => setText(e.target.value)} />
        <br />
        <button type="submit" className="border border-gray-500 bg-white px-3 py-1">Sign in</button>{" "}
        {token && !isMockMode() && <button type="button" className="border border-gray-500 bg-white px-3 py-1" onClick={() => setToken(null)}>Sign out</button>}
      </form>
      <p><Link className="text-blue-700 underline" href="/enrolments">Go to My enrolments</Link></p>
    </main>
  );
}
