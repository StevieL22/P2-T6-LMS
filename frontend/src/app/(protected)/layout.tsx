"use client";

import { useEffect } from "react";
import type { ReactNode } from "react";
import { usePathname, useRouter } from "next/navigation";

import AuthenticatedNav from "@/components/layout/AuthenticatedNav";
import { getDashboardPath } from "@/lib/auth";
import { useAuth } from "@/contexts/AuthContext";
import type { RoleName } from "@/types/auth";

interface ProtectedLayoutProps {
    children: ReactNode;
}

const RESTRICTED_ROUTES: Array<{ prefix: string; role: RoleName }> = [
    { prefix: "/admin", role: "ADMIN" },
    { prefix: "/trainer", role: "TRAINER" },
    { prefix: "/learner", role: "LEARNER" },
];

export default function ProtectedLayout({
    children,
}: ProtectedLayoutProps) {
    const { user, isAuthenticated, isLoading } = useAuth();
    const router = useRouter();
    const pathname = usePathname();
    const restriction = RESTRICTED_ROUTES.find(
        ({ prefix }) => pathname === prefix || pathname.startsWith(`${prefix}/`),
    );
    const unauthorized = Boolean(
        restriction && user && user.role !== restriction.role,
    );

    useEffect(() => {
        if (isLoading) return;

        if (!isAuthenticated || !user) {
            router.replace("/auth");
            return;
        }

        if (restriction && user.role !== restriction.role) {
            router.replace(getDashboardPath(user.role));
        }
    }, [isAuthenticated, isLoading, restriction, router, user]);

    if (isLoading) {
        return <main className="route-status" role="status">Restoring your session...</main>;
    }

    if (!isAuthenticated || !user) {
        return <main className="route-status" role="status">Redirecting to sign in...</main>;
    }

    if (unauthorized) {
        return (
            <main className="route-status" role="alert">
                You do not have permission to view this page. Returning to your dashboard...
            </main>
        );
    }

    return (
        <>
            <AuthenticatedNav />
            <div className="app-content">{children}</div>
        </>
    );
}
