"use client";

import { useSyncExternalStore } from "react";
import { AUTH_CHANGED_EVENT, getCurrentRoles, getDemoRole, getToken, isMockMode, type Role } from "@/services/m4Api";

function subscribe(onChange: () => void) {
  window.addEventListener("storage", onChange);
  window.addEventListener(AUTH_CHANGED_EVENT, onChange);
  return () => {
    window.removeEventListener("storage", onChange);
    window.removeEventListener(AUTH_CHANGED_EVENT, onChange);
  };
}

let cachedKey: string | null = null;
let cachedRoles: Role[] = [];
const NO_ROLES: Role[] = [];

function rolesSnapshot(): Role[] {
  const key = `${isMockMode()}|${getToken() ?? ""}|${isMockMode() ? getDemoRole() : ""}`;
  if (key !== cachedKey) {
    cachedKey = key;
    cachedRoles = getCurrentRoles();
  }
  return cachedRoles;
}

/** The signed-in user's roles: from the stored JWT, or the role picked on /login in sample-data mode. */
export function useRoles(): Role[] {
  return useSyncExternalStore(subscribe, rolesSnapshot, () => NO_ROLES);
}

/** True for TRAINER or ADMIN: shows the quiz builder and publish buttons. */
export function useCanManage(): boolean {
  const roles = useRoles();
  return roles.includes("TRAINER") || roles.includes("ADMIN");
}

/** The stored JWT, or null. */
export function useToken(): string | null {
  return useSyncExternalStore(subscribe, getToken, () => null);
}

/** True when the signed-in user is a LEARNER: shows enrol, take quiz and attempt history. */
export function useIsLearner(): boolean {
  return useRoles().includes("LEARNER");
}
