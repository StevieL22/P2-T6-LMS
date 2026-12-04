"use client";

import { useAuth } from "@/contexts/AuthContext";
import { useRouter } from "next/navigation";
import Link from "next/link";

export default function TrainerDashboard() {
    const { user, logout } = useAuth();
    const router = useRouter();

    function handleLogout() {
        logout();
        router.push("/auth");
    }

    return (
        <main>
            <h1>Trainer Dashboard</h1>
            <h2>Hello, {user?.firstName}!</h2>
            <p>Welcome to the Team 6 LMS Trainer Dashboard.</p>
            <p>Role: {user?.role}</p>

            <Link href="/profile">My Profile</Link>
            <button onClick={handleLogout}>
                Logout
            </button>
        </main>
    );
}