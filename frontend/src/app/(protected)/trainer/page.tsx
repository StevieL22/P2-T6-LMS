"use client";

import { useAuth } from "@/contexts/AuthContext";

export default function TrainerDashboard() {
    const { user } = useAuth();

    return (
        <main>
            <h1>Trainer Dashboard</h1>
            <h2>Hello, {user?.firstName}!</h2>
            <p>Welcome to the Team 6 LMS Trainer Dashboard.</p>
            <p>Role: {user?.role}</p>
        </main>
    );
}