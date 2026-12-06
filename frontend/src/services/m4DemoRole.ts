// Which role the sample-data mode pretends to be (NEXT_PUBLIC_M4_MOCK=true).
// Stored in localStorage so it survives page changes; ADMIN until changed on /login.
// Kept apart from m4Api.ts so the mock backend can read it without an import loop.

export type Role = "ADMIN" | "TRAINER" | "LEARNER";

export const ROLES: Role[] = ["ADMIN", "TRAINER", "LEARNER"];
export const DEFAULT_DEMO_ROLE: Role = "ADMIN";
export const DEMO_ROLE_STORAGE_KEY = "m4DemoRole";
/** Fired on window when the token or the demo role changes in this tab. */
export const AUTH_CHANGED_EVENT = "m4-auth-changed";

/** "learner", " Learner ", "ROLE_LEARNER" -> "LEARNER". Anything else -> null. */
export function parseRole(text: string): Role | null {
  const t = text.trim().toUpperCase().replace(/^ROLE_/, "");
  return (ROLES as string[]).includes(t) ? (t as Role) : null;
}

export function getDemoRole(): Role {
  if (typeof window === "undefined") return DEFAULT_DEMO_ROLE;
  return parseRole(window.localStorage.getItem(DEMO_ROLE_STORAGE_KEY) ?? "") ?? DEFAULT_DEMO_ROLE;
}

export function setDemoRole(role: Role) {
  if (typeof window === "undefined") return;
  window.localStorage.setItem(DEMO_ROLE_STORAGE_KEY, role);
  window.dispatchEvent(new Event(AUTH_CHANGED_EVENT));
}
