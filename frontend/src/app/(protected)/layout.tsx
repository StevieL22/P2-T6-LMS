"use client";

import { useEffect } from "react";
import type { ReactNode } from "react";
import { usePathname, useRouter } from "next/navigation";

import { useAuth } from "@/contexts/AuthContext";
import type { RoleName } from "@/types/auth";

interface ProtectedLayoutProps {
    children: ReactNode;
}

const ROLE_DASHBOARDS: Record<RoleName, string> = {
    ADMIN: "/admin",
    TRAINER: "/trainer",
    LEARNER: "/learner",
};

const REQUIRED_ROLES: Record<string, RoleName> = {
    "/admin": "ADMIN",
    "/trainer": "TRAINER",
    "/learner": "LEARNER",
};

export default function ProtectedLayout({
    children,
}: ProtectedLayoutProps) {
    const { user, isAuthenticated, isLoading } = useAuth();
    const router = useRouter();
    const pathname = usePathname();

    const requiredRole = REQUIRED_ROLES[pathname];

    useEffect(() => {
        if (isLoading) return;

        if (!isAuthenticated || !user) {
            router.replace("/auth");
            return;
        }

        if (requiredRole && user.role !== requiredRole) {
            router.replace(ROLE_DASHBOARDS[user.role]);
        }
    }, [
        isAuthenticated,
        isLoading,
        user,
        requiredRole,
        router,
    ]);

    if (isLoading || !isAuthenticated || !user) {
        return null;
    }

    if (requiredRole && user.role !== requiredRole) {
        return null;
    }

    return <>{children}</>;
}