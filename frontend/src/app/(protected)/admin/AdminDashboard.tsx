"use client";

import { useCallback, useEffect, useState } from "react";
import { useAuth } from "@/contexts/AuthContext";
import { useRouter } from "next/navigation";
import {
    getAllUsers,
    updateUserRole,
    updateUserStatus,
} from "@/services/user-service";
import { getApiErrorMessage } from "@/lib/api-error";
import type { UserProfile, UserRole } from "@/types/api";
import styles from "./admin.module.css";
import Link from "next/link";

export const instant = false;

export default function AdminDashboard() {
    const { user, logout } = useAuth();
    const router = useRouter();

    const [users, setUsers] = useState<UserProfile[]>([]);
    const [selectedRoles, setSelectedRoles] = useState<
        Record<number, UserRole>
    >({});
    const [loading, setLoading] = useState(true);
    const [updatingUserId, setUpdatingUserId] = useState<number | null>(null);
    const [error, setError] = useState<string | null>(null);
    const [success, setSuccess] = useState<string | null>(null);

    const loadUsers = useCallback(async () => {
        setLoading(true);
        setError(null);
        setSuccess(null);

        try {
            const data = await getAllUsers();
            setUsers(data);
            setSelectedRoles({});
        } catch (err) {
            setError(getApiErrorMessage(err, "Unable to load users."));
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

    async function handleRoleUpdate(account: UserProfile) {
        const newRole =
            selectedRoles[account.userId] ?? account.role;

        if (newRole === account.role) {
            return;
        }

        const confirmed = window.confirm(
            `Change ${account.email}'s role from ${account.role} to ${newRole}?`,
        );

        if (!confirmed) {
            setSelectedRoles((previous) => ({
                ...previous,
                [account.userId]: account.role,
            }));
            return;
        }

        setUpdatingUserId(account.userId);
        setError(null);
        setSuccess(null);

        try {
            const updatedUser = await updateUserRole(
                account.userId,
                newRole,
            );

            setUsers((previous) =>
                previous.map((existing) =>
                    existing.userId === updatedUser.userId
                        ? updatedUser
                        : existing,
                ),
            );

            setSelectedRoles((previous) => {
                const next = { ...previous };
                delete next[account.userId];
                return next;
            });

            setSuccess(
                `${updatedUser.email}'s role was changed to ${updatedUser.role}.`,
            );
        } catch (err) {
            setError(
                getApiErrorMessage(err, "Unable to update user role."),
            );
        } finally {
            setUpdatingUserId(null);
        }
    }

    async function handleStatusUpdate(account: UserProfile) {
        const newStatus = !account.active;

        if (
            !newStatus &&
            account.userId === user?.userId
        ) {
            setError("You cannot deactivate your own account.");
            return;
        }

        const activeAdministrators = users.filter(
            (existing) =>
                existing.active && existing.role === "ADMIN",
        ).length;

        if (
            !newStatus &&
            account.role === "ADMIN" &&
            activeAdministrators <= 1
        ) {
            setError(
                "You cannot deactivate the last active administrator.",
            );
            return;
        }

        const action = newStatus ? "activate" : "deactivate";

        const confirmed = window.confirm(
            `Are you sure you want to ${action} ${account.email}'s account?`,
        );

        if (!confirmed) {
            return;
        }

        setUpdatingUserId(account.userId);
        setError(null);
        setSuccess(null);

        try {
            const updatedUser = await updateUserStatus(
                account.userId,
                newStatus,
            );

            setUsers((previous) =>
                previous.map((existing) =>
                    existing.userId === updatedUser.userId
                        ? updatedUser
                        : existing,
                ),
            );

            setSuccess(
                `${updatedUser.email}'s account was ${
                    updatedUser.active ? "activated" : "deactivated"
                } successfully.`,
            );
        } catch (err) {
            setError(
                getApiErrorMessage(
                    err,
                    "Unable to update account status.",
                ),
            );
        } finally {
            setUpdatingUserId(null);
        }
    }

    const activeUsers = users.filter(
        (account) => account.active,
    ).length;

    const administrators = users.filter(
        (account) => account.role === "ADMIN",
    ).length;

    const activeAdministrators = users.filter(
        (account) =>
            account.active && account.role === "ADMIN",
    ).length;

    return (
        <main className={styles.dashboard}>
            <header className={styles.header}>
                <div className={styles.heading}>
                    <h1>Admin Dashboard</h1>
                    <p>Team 6 Learning Management System</p>
                </div>

                <Link
                    href="/profile"
                    className={styles.logoutButton}
                >
                    My Profile
                </Link>
                <button
                    className={styles.logoutButton}
                    onClick={handleLogout}
                >
                    Logout
                </button>
            </header>

            <section className={styles.welcome}>
                <h2>Hello, {user?.firstName}!</h2>
                <p>
                    Welcome to the LMS administration portal.
                    Manage users, roles, and account access.
                </p>
            </section>

            <section className={styles.statsGrid}>
                <div className={styles.statCard}>
                    <p className={styles.statLabel}>Total Users</p>
                    <p className={styles.statValue}>
                        {users.length}
                    </p>
                </div>

                <div className={styles.statCard}>
                    <p className={styles.statLabel}>Active Users</p>
                    <p className={styles.statValue}>
                        {activeUsers}
                    </p>
                </div>

                <div className={styles.statCard}>
                    <p className={styles.statLabel}>
                        Administrators
                    </p>
                    <p className={styles.statValue}>
                        {administrators}
                    </p>
                </div>
            </section>

            <section className={styles.section}>
                <div className={styles.sectionHeader}>
                    <div>
                        <h2>User Management</h2>
                        <p>
                            View registered users and manage their
                            roles and account access.
                        </p>
                    </div>

                    <button
                        className={styles.primaryButton}
                        onClick={() => void loadUsers()}
                        disabled={
                            loading || updatingUserId !== null
                        }
                    >
                        {loading ? "Loading..." : "Refresh Users"}
                    </button>
                </div>

                {error && (
                    <p className={styles.error} role="alert">
                        {error}
                    </p>
                )}

                {success && (
                    <p className={styles.success} role="status">
                        {success}
                    </p>
                )}

                {loading ? (
                    <div className={styles.emptyState}>
                        Loading users...
                    </div>
                ) : users.length === 0 ? (
                    <div className={styles.emptyState}>
                        No users found.
                    </div>
                ) : (
                    <>
                        <p className={styles.statLabel}>
                            Showing {users.length} registered users
                        </p>

                        <div className={styles.tableWrapper}>
                            <table className={styles.userTable}>
                                <thead>
                                    <tr>
                                        <th>ID</th>
                                        <th>Name</th>
                                        <th>Email</th>
                                        <th>Role</th>
                                        <th>Status</th>
                                        <th>Created</th>
                                        <th>Manage Role</th>
                                        <th>Manage Status</th>
                                    </tr>
                                </thead>

                                <tbody>
                                    {users.map((account) => {
                                        const isLastActiveAdmin =
                                            account.active &&
                                            account.role === "ADMIN" &&
                                            activeAdministrators <= 1;

                                        const isSelf =
                                            account.userId === user?.userId;

                                        return (
                                            <tr key={account.userId}>
                                                <td>{account.userId}</td>

                                                <td className={styles.userName}>
                                                    {account.firstName}{" "}
                                                    {account.lastName}
                                                </td>

                                                <td>{account.email}</td>

                                                <td>{account.role}</td>

                                                <td>
                                                    <span
                                                        className={
                                                            account.active
                                                                ? styles.activeBadge
                                                                : styles.inactiveBadge
                                                        }
                                                    >
                                                        {account.active
                                                            ? "Active"
                                                            : "Inactive"}
                                                    </span>
                                                </td>

                                                <td>
                                                    {new Date(
                                                        account.createdAt,
                                                    ).toLocaleDateString()}
                                                </td>

                                                <td>
                                                    <select
                                                        className={styles.roleSelect}
                                                        aria-label={`Role for ${account.email}`}
                                                        value={
                                                            selectedRoles[
                                                                account.userId
                                                            ] ?? account.role
                                                        }
                                                        disabled={
                                                            updatingUserId !== null
                                                        }
                                                        onChange={(event) =>
                                                            setSelectedRoles(
                                                                (previous) => ({
                                                                    ...previous,
                                                                    [account.userId]:
                                                                        event.target
                                                                            .value as UserRole,
                                                                }),
                                                            )
                                                        }
                                                    >
                                                        <option value="ADMIN">
                                                            Admin
                                                        </option>
                                                        <option value="TRAINER">
                                                            Trainer
                                                        </option>
                                                        <option value="LEARNER">
                                                            Learner
                                                        </option>
                                                    </select>

                                                    <button
                                                        className={
                                                            styles.actionButton
                                                        }
                                                        onClick={() =>
                                                            void handleRoleUpdate(
                                                                account,
                                                            )
                                                        }
                                                        disabled={
                                                            updatingUserId !== null ||
                                                            (selectedRoles[
                                                                account.userId
                                                            ] ?? account.role) ===
                                                                account.role
                                                        }
                                                    >
                                                        {updatingUserId ===
                                                        account.userId
                                                            ? "Updating..."
                                                            : "Update Role"}
                                                    </button>
                                                </td>

                                                <td>
                                                    <button
                                                        className={`${styles.statusButton} ${
                                                            account.active
                                                                ? styles.deactivateButton
                                                                : styles.activateButton
                                                        }`}
                                                        onClick={() =>
                                                            void handleStatusUpdate(
                                                                account,
                                                            )
                                                        }
                                                        disabled={
                                                            updatingUserId !== null ||
                                                            (account.active &&
                                                                (isSelf ||
                                                                    isLastActiveAdmin))
                                                        }
                                                        title={
                                                            isSelf &&
                                                            account.active
                                                                ? "You cannot deactivate your own account"
                                                                : isLastActiveAdmin
                                                                    ? "Cannot deactivate the last active administrator"
                                                                    : undefined
                                                        }
                                                    >
                                                        {updatingUserId ===
                                                        account.userId
                                                            ? "Updating..."
                                                            : account.active
                                                                ? "Deactivate"
                                                                : "Activate"}
                                                    </button>
                                                </td>
                                            </tr>
                                        );
                                    })}
                                </tbody>
                            </table>
                        </div>
                    </>
                )}
            </section>
        </main>
    );
}