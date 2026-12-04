import api from "@/services/api";
import type {
    UpdateUserProfileRequest,
    UserProfileResponse,
} from "@/types/auth";
import type { UserProfile, UserRole } from "@/types/api";

export async function getAllUsers(): Promise<UserProfile[]> {
    const response = await api.get<UserProfile[]>("/api/v1/users");
    return response.data;
}

export async function updateUserRole(
    userId: number,
    role: UserRole,
): Promise<UserProfile> {
    const response = await api.patch<UserProfile>(
        `/api/v1/users/${userId}/role`,
        { role },
    );

    return response.data;
}

export async function updateUserStatus(
    userId: number,
    active: boolean,
): Promise<UserProfile> {
    const response = await api.patch<UserProfile>(
        `/api/v1/users/${userId}/status`,
        { active },
    );

    return response.data;
}

export async function updateCurrentUserProfile(
    request: UpdateUserProfileRequest,
): Promise<UserProfileResponse> {
    const response = await api.patch<UserProfileResponse>(
        "/api/v1/users/me",
        request,
    );

    return response.data;
}