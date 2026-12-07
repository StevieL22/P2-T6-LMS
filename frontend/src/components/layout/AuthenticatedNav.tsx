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
        { href: "/admin/courses", label: "Course management" },
        { href: "/courses", label: "Courses" },
        { href: "/reviews/moderation", label: "Review moderation" },
        { href: "/reviews/insights", label: "Trainer insights" },
        { href: "/admin/reports", label: "Reports" },
        { href: "/content", label: "Learning content" },
        { href: "/notifications", label: "Notifications" },
        { href: "/profile", label: "Profile" },
    ],
    TRAINER: [
        { href: "/trainer/courses", label: "My courses" },
        { href: "/courses", label: "Courses" },
        { href: "/reviews/trainer", label: "Course feedback" },
        { href: "/reviews/teaching", label: "Teaching feedback" },
        { href: "/content", label: "Learning content" },
        { href: "/notifications", label: "Notifications" },
        { href: "/profile", label: "Profile" },
    ],
    LEARNER: [
        { href: myLearningPath, label: "My courses" },
        { href: "/courses", label: "Courses" },
        { href: "/reviews", label: "My reviews" },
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
