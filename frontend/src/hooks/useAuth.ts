"use client";

import { useSyncExternalStore } from "react";
import { AUTH_CHANGED_EVENT, getCurrentRoles, getToken, isMockMode, type Role } from "@/services/m4Api";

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
  const key = `${isMockMode()}|${getToken() ?? ""}`;
  if (key !== cachedKey) {
    cachedKey = key;
    cachedRoles = getCurrentRoles();
  }
  return cachedRoles;
}

/** The signed-in user's roles, read from the stored JWT (all roles in demo mode). */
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
