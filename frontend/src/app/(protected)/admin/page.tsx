"use client";

import { useCallback, useEffect, useState } from "react";
import { useAuth } from "@/contexts/AuthContext";
import { useRouter } from "next/navigation";
import { getAllUsers } from "@/services/user-service";
import type { UserProfile } from "@/types/api";

export default function AdminDashboard() {
    const { user, logout } = useAuth();
    const router = useRouter();

    const [users, setUsers] = useState<UserProfile[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    const loadUsers = useCallback(async () => {
        setLoading(true);
        setError(null);

        try {
            const data = await getAllUsers();
            setUsers(data);
        } catch {
            setError("Unable to load users. Please try again.");
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        void loadUsers();
    }, [loadUsers]);

    function handleLogout() {
        logout();
        router.push("/auth");
    }

    return (
        <main>
            <header>
                <h1>Admin Dashboard</h1>
                <h2>Hello, {user?.firstName}!</h2>
                <p>Welcome to the Team 6 LMS Admin Dashboard.</p>
                <p>Role: {user?.role}</p>

                <button onClick={handleLogout}>
                    Logout
                </button>
            </header>

            <section>
                <h2>User Management</h2>
                <p>View and manage registered LMS users.</p>

                <button
                    onClick={() => void loadUsers()}
                    disabled={loading}
                >
                    {loading ? "Loading..." : "Refresh Users"}
                </button>

                {error && (
                    <p role="alert">{error}</p>
                )}

                {loading ? (
                    <p>Loading users...</p>
                ) : users.length === 0 ? (
                    <p>No users found.</p>
                ) : (
                    <div>
                        <p>Total users: {users.length}</p>

                        <table>
                            <thead>
                                <tr>
                                    <th>ID</th>
                                    <th>Name</th>
                                    <th>Email</th>
                                    <th>Role</th>
                                    <th>Status</th>
                                    <th>Created</th>
                                </tr>
                            </thead>

                            <tbody>
                                {users.map((account) => (
                                    <tr key={account.userId}>
                                        <td>{account.userId}</td>
                                        <td>
                                            {account.firstName} {account.lastName}
                                        </td>
                                        <td>{account.email}</td>
                                        <td>{account.role}</td>
                                        <td>
                                            {account.active ? "Active" : "Inactive"}
                                        </td>
                                        <td>
                                            {new Date(
                                                account.createdAt,
                                            ).toLocaleDateString()}
                                        </td>
                                    </tr>
                                ))}
                            </tbody>
                        </table>
                    </div>
                )}
            </section>
        </main>
    );
}
