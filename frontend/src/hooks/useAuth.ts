"use client";

import { useEffect } from "react";

import { useAuth as useM1Auth } from "@/contexts/AuthContext";
import { isMockMode, setDemoRole, type Role } from "@/services/m4Api";

/** M4 screens use M1's authenticated identity; the backend remains the authorization authority. */
export function useRoles(): Role[] {
  const { user, accessToken, isAuthenticated } = useM1Auth();
  const role = user?.role;

  useEffect(() => {
    if (isMockMode() && role) {
      setDemoRole(role);
    }
  }, [role]);

  return isAuthenticated && accessToken && user ? [user.role] : [];
}

export function useCanManage(): boolean {
  const roles = useRoles();
  return roles.includes("TRAINER") || roles.includes("ADMIN");
}

export function useIsLearner(): boolean {
  return useRoles().includes("LEARNER");
}
