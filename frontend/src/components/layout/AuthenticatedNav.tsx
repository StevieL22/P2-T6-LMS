"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";

import NotificationBell from "@/components/notifications/NotificationBell";
import { useAuth } from "@/contexts/AuthContext";
import { myLearningPath } from "@/features/content/paths";
import { getDashboardPath } from "@/lib/auth";
import type { RoleName } from "@/types/auth";

interface NavigationLink {
    href: string;
    label: string;
}

const NAVIGATION: Record<RoleName, NavigationLink[]> = {
    ADMIN: [
        { href: "/admin", label: "Dashboard" },
        { href: "/courses", label: "Courses" },
        { href: "/admin/reports", label: "Reports" },
        { href: "/content", label: "Learning content" },
        { href: "/notifications", label: "Notifications" },
        { href: "/profile", label: "Profile" },
    ],
    TRAINER: [
        { href: "/trainer", label: "Dashboard" },
        { href: "/courses", label: "Courses" },
        { href: "/trainer/courses", label: "My courses" },
        { href: "/content", label: "Learning content" },
        { href: "/notifications", label: "Notifications" },
        { href: "/profile", label: "Profile" },
    ],
    LEARNER: [
        { href: "/learner", label: "Dashboard" },
        { href: "/courses", label: "Courses" },
        { href: myLearningPath, label: "My Learning" },
        { href: "/notifications", label: "Notifications" },
        { href: "/profile", label: "Profile" },
    ],
};

export default function AuthenticatedNav() {
    const { user, logout } = useAuth();
    const pathname = usePathname();
    const router = useRouter();

    if (!user) return null;

    function handleLogout() {
        logout();
        router.replace("/auth");
    }

    return (
        <header className="app-header">
            <Link className="app-brand" href={getDashboardPath(user.role)}>
                Team 6 LMS
            </Link>
            <nav className="app-nav" aria-label="Main navigation">
                {NAVIGATION[user.role].map(({ href, label }) => (
                    <Link
                        key={href}
                        href={href}
                        aria-current={pathname === href ? "page" : undefined}
                    >
                        {label}
                    </Link>
                ))}
            </nav>
            <div className="app-account">
                <NotificationBell />
                <span>{user.firstName} · {user.role}</span>
                <button type="button" onClick={handleLogout}>
                    Log out
                </button>
            </div>
        </header>
    );
}
