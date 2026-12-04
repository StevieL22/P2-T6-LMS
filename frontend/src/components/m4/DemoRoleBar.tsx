"use client";

import { useEffect, useRef, useState } from "react";
import { useRoles, useToken } from "@/hooks/useAuth";
import { getToken, isDemoLoginEnabled, isMockMode, isTokenExpired, ROLES, signInAsRole, type Role } from "@/services/m4Api";

/**
 * DEMO ONLY. Shows which role the screens are acting as, with one-click switching.
 * Appears in sample-data mode and in live demo mode (NEXT_PUBLIC_M4_DEMO_LOGIN=true);
 * hidden otherwise. In live demo mode with no valid token it signs in as ADMIN, the default.
 */
export function DemoRoleBar() {
  const roles = useRoles();
  const token = useToken(); // re-runs the default check after sign-out
  const [busy, setBusy] = useState<Role | null>(null);
  const [failed, setFailed] = useState(false);
  const triedDefault = useRef(false);
  const live = isDemoLoginEnabled();
  const enabled = isMockMode() || live;

  useEffect(() => {
    if (!live || triedDefault.current) return;
    // Read storage directly: during hydration the hook value is still the server's null.
    const stored = getToken();
    if (stored && !isTokenExpired(stored)) return;
    triedDefault.current = true;
    signInAsRole("ADMIN").catch(() => setFailed(true));
  }, [live, token]);

  if (!enabled) return null;

  async function pick(role: Role) {
    setBusy(role);
    setFailed(false);
    try {
      await signInAsRole(role);
    } catch {
      setFailed(true);
    } finally {
      setBusy(null);
    }
  }

  return (
    <div className="ml-auto flex items-center gap-2 text-xs" aria-label="Demo role">
      <span className="font-semibold uppercase tracking-wider text-slate-500">Viewing as</span>
      <div className="flex rounded-full bg-slate-200 p-0.5">
        {ROLES.map((r) => {
          const active = roles.includes(r);
          return (
            <button
              key={r}
              type="button"
              aria-pressed={active}
              disabled={busy !== null}
              onClick={() => !active && pick(r)}
              className={`rounded-full px-3 py-1 font-bold ${active ? "bg-slate-900 text-white" : "text-slate-700 hover:bg-white"}`}
            >
              {busy === r ? "…" : r.charAt(0) + r.slice(1).toLowerCase()}
            </button>
          );
        })}
      </div>
      {failed && <span className="text-rose-700">Backend not reachable</span>}
    </div>
  );
}
