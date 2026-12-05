import type { RoleName } from "@/types/auth";

export interface ApiErrorResponse {
    message?: string;
    error?: string;
    detail?: string;
    errors?: string[] | Record<string, string>;
}

export type UserRole = RoleName;

export interface UserProfile {
    userId: number;
    email: string;
    firstName: string;
    lastName: string;
    phone: string | null;
    active: boolean;
    role: UserRole;
    createdAt: string;
    updatedAt: string;
}