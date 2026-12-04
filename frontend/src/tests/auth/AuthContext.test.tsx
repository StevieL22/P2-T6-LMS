import { beforeEach, describe, expect, test } from "@jest/globals";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import "@testing-library/jest-dom";

import { AuthProvider, useAuth } from "@/contexts/AuthContext";
import api from "@/services/api";
import type { AuthenticationResponse, UserProfileResponse } from "@/types/auth";

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn() },
    setApiAccessToken: jest.fn(),
}));

const mockedApi = api as unknown as { get: jest.Mock };

const profile: UserProfileResponse = {
    userId: 7,
    email: "learner@example.test",
    firstName: "Test",
    lastName: "Learner",
    phone: null,
    active: true,
    role: "LEARNER",
    createdAt: "2026-01-01T00:00:00Z",
    updatedAt: "2026-01-01T00:00:00Z",
};

function AuthState() {
    const { user, isAuthenticated, isLoading, logout } = useAuth();

    return (
        <div>
            <p data-testid="state">
                {isLoading ? "loading" : isAuthenticated ? user?.email : "signed out"}
            </p>
            <button type="button" onClick={logout}>Log out</button>
        </div>
    );
}

describe("AuthProvider", () => {
    beforeEach(() => {
        window.sessionStorage.clear();
        mockedApi.get.mockReset();
        mockedApi.get.mockResolvedValue({ data: profile });
    });

    test("restores and verifies a saved session after refresh", async () => {
        window.sessionStorage.setItem("lms.accessToken", "saved-jwt");

        render(
            <AuthProvider>
                <AuthState />
            </AuthProvider>,
        );

        await waitFor(() => {
            expect(screen.getByTestId("state")).toHaveTextContent(
                "learner@example.test",
            );
        });
        expect(mockedApi.get).toHaveBeenCalledWith("/api/v1/users/me");
    });

    test("logout clears the saved token and authenticated state", async () => {
        window.sessionStorage.setItem("lms.accessToken", "saved-jwt");

        render(
            <AuthProvider>
                <AuthState />
            </AuthProvider>,
        );

        await screen.findByText("learner@example.test");
        fireEvent.click(screen.getByRole("button", { name: "Log out" }));

        expect(screen.getByTestId("state")).toHaveTextContent("signed out");
        expect(window.sessionStorage.getItem("lms.accessToken")).toBeNull();
    });

    test("login stores the JWT and loads the backend profile", async () => {
        const response: AuthenticationResponse = {
            userId: profile.userId,
            email: profile.email,
            role: profile.role,
            accessToken: "new-jwt",
            tokenType: "Bearer",
            expiresIn: 900,
        };
        function LoginControl() {
            const { login } = useAuth();
            return (
                <button type="button" onClick={() => void login(response)}>
                    Log in
                </button>
            );
        }

        render(
            <AuthProvider>
                <AuthState />
                <LoginControl />
            </AuthProvider>,
        );

        fireEvent.click(screen.getByRole("button", { name: "Log in" }));

        await waitFor(() => {
            expect(screen.getByTestId("state")).toHaveTextContent(
                "learner@example.test",
            );
        });
        expect(window.sessionStorage.getItem("lms.accessToken")).toBe("new-jwt");
    });
});
