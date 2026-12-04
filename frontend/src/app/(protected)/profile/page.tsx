
"use client";

import { useEffect, useState } from "react";
import Link from "next/link";

import { useAuth } from "@/contexts/AuthContext";
import { getCurrentUser } from "@/services/auth-service";
import { updateCurrentUserProfile } from "@/services/user-service";
import { getApiErrorMessage } from "@/lib/api-error";

import type { UserProfileResponse } from "@/types/auth";

import styles from "./profile.module.css";

interface ProfileForm {
    firstName: string;
    lastName: string;
    phone: string;
}

export default function ProfilePage() {
    const { user, updateUser, isDemo } = useAuth();

    const [profile, setProfile] =
        useState<UserProfileResponse | null>(null);

    const [form, setForm] = useState<ProfileForm>({
        firstName: "",
        lastName: "",
        phone: "",
    });

    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [success, setSuccess] = useState<string | null>(null);

    useEffect(() => {
        let active = true;

        async function loadProfile() {
            if (!user) {
                setLoading(false);
                return;
            }

            if (isDemo) {
                setProfile(user);
                setForm({
                    firstName: user.firstName,
                    lastName: user.lastName,
                    phone: user.phone ?? "",
                });
                setLoading(false);
                return;
            }

            try {
                const currentUser = await getCurrentUser();

                if (!active) return;

                setProfile(currentUser);
                setForm({
                    firstName: currentUser.firstName,
                    lastName: currentUser.lastName,
                    phone: currentUser.phone ?? "",
                });
            } catch (err) {
                if (active) {
                    setError(
                        getApiErrorMessage(
                            err,
                            "Unable to load your profile.",
                        ),
                    );
                }
            } finally {
                if (active) setLoading(false);
            }
        }

        void loadProfile();

        return () => {
            active = false;
        };
    }, [user, isDemo]);

    function handleChange(
        event: React.ChangeEvent<HTMLInputElement>,
    ) {
        const { name, value } = event.target;

        setForm((previous) => ({
            ...previous,
            [name]: value,
        }));

        setError(null);
        setSuccess(null);
    }

    async function handleSubmit(
        event: React.FormEvent<HTMLFormElement>,
    ) {
        event.preventDefault();

        if (!form.firstName.trim() || !form.lastName.trim()) {
            setError("First name and last name are required.");
            return;
        }

        if (form.phone.trim().length > 15) {
            setError("Phone number cannot exceed 15 characters.");
            return;
        }

        if (isDemo) {
            setError(
                "Profile updates are unavailable for demo accounts.",
            );
            return;
        }

        setSaving(true);
        setError(null);
        setSuccess(null);

        try {
            const updatedProfile = await updateCurrentUserProfile({
                firstName: form.firstName.trim(),
                lastName: form.lastName.trim(),
                phone: form.phone.trim(),
            });

            setProfile(updatedProfile);
            updateUser(updatedProfile);

            setForm({
                firstName: updatedProfile.firstName,
                lastName: updatedProfile.lastName,
                phone: updatedProfile.phone ?? "",
            });

            setSuccess("Your profile was updated successfully.");
        } catch (err) {
            setError(
                getApiErrorMessage(
                    err,
                    "Unable to update your profile.",
                ),
            );
        } finally {
            setSaving(false);
        }
    }

    if (loading) {
        return (
            <main className={styles.page}>
                <div className={styles.card}>
                    <p>Loading your profile...</p>
                </div>
            </main>
        );
    }

    if (!profile) {
        return (
            <main className={styles.page}>
                <div className={styles.card}>
                    <h1>My Profile</h1>
                    <p className={styles.error}>
                        {error ?? "Unable to load your profile."}
                    </p>
                </div>
            </main>
        );
    }

    return (
        <main className={styles.page}>
            <div className={styles.container}>
                <header className={styles.header}>
                    <div>
                        <p className={styles.eyebrow}>
                            ACCOUNT SETTINGS
                        </p>
                        <h1>My Profile</h1>
                        <p className={styles.subtitle}>
                            View and manage your personal information.
                        </p>
                    </div>

                    <Link
                        href={
                            profile.role === "ADMIN"
                                ? "/admin"
                                : profile.role === "TRAINER"
                                  ? "/trainer"
                                  : "/learner"
                        }
                        className={styles.backLink}
                    >
                        Back to Dashboard
                    </Link>
                </header>

                {isDemo && (
                    <div className={styles.info} role="status">
                        You are using a demo account. Profile changes
                        cannot be saved.
                    </div>
                )}

                <section className={styles.card}>
                    <div className={styles.cardHeader}>
                        <div>
                            <h2>Personal Information</h2>
                            <p>
                                Update the information associated with
                                your account.
                            </p>
                        </div>

                        <span className={styles.roleBadge}>
                            {profile.role}
                        </span>
                    </div>

                    {error && (
                        <div className={styles.error} role="alert">
                            {error}
                        </div>
                    )}

                    {success && (
                        <div className={styles.success} role="status">
                            {success}
                        </div>
                    )}

                    <form
                        className={styles.form}
                        onSubmit={handleSubmit}
                    >
                        <div className={styles.field}>
                            <label htmlFor="firstName">
                                First Name
                            </label>
                            <input
                                id="firstName"
                                name="firstName"
                                type="text"
                                value={form.firstName}
                                onChange={handleChange}
                                maxLength={40}
                                required
                                disabled={saving || isDemo}
                            />
                        </div>

                        <div className={styles.field}>
                            <label htmlFor="lastName">
                                Last Name
                            </label>
                            <input
                                id="lastName"
                                name="lastName"
                                type="text"
                                value={form.lastName}
                                onChange={handleChange}
                                maxLength={40}
                                required
                                disabled={saving || isDemo}
                            />
                        </div>

                        <div className={styles.field}>
                            <label htmlFor="email">
                                Email Address
                            </label>
                            <input
                                id="email"
                                type="email"
                                value={profile.email}
                                disabled
                                readOnly
                            />
                            <small>
                                Email addresses cannot be changed here.
                            </small>
                        </div>

                        <div className={styles.field}>
                            <label htmlFor="phone">
                                Phone Number
                            </label>
                            <input
                                id="phone"
                                name="phone"
                                type="tel"
                                value={form.phone}
                                onChange={handleChange}
                                maxLength={15}
                                disabled={saving || isDemo}
                                placeholder="Enter your phone number"
                            />
                        </div>

                        <div className={styles.accountDetails}>
                            <div>
                                <span>Account Status</span>
                                <strong
                                    className={
                                        profile.active
                                            ? styles.active
                                            : styles.inactive
                                    }
                                >
                                    {profile.active
                                        ? "Active"
                                        : "Inactive"}
                                </strong>
                            </div>

                            <div>
                                <span>Member Since</span>
                                <strong>
                                    {new Date(
                                        profile.createdAt,
                                    ).toLocaleDateString()}
                                </strong>
                            </div>
                        </div>

                        <div className={styles.actions}>
                            <button
                                type="submit"
                                disabled={saving || isDemo}
                            >
                                {saving
                                    ? "Saving Changes..."
                                    : "Save Changes"}
                            </button>
                        </div>
                    </form>
                </section>
            </div>
        </main>
    );
}
