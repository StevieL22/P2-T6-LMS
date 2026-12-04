"use client";

import {
    createContext,
    useCallback,
    useContext,
    useEffect,
    useMemo,
    useState,
} from "react";
import type React from "react";

import { getCurrentUser } from "@/services/auth-service";
import { setApiAccessToken } from "@/services/api";
import type {
    AuthenticationResponse,
    UserProfileResponse,
} from "@/types/auth";

const ACCESS_TOKEN_KEY = "lms.accessToken";
const UNAUTHORIZED_EVENT = "lms:unauthorized";

interface AuthContextValue {
    user: UserProfileResponse | null;
    accessToken: string | null;
    isAuthenticated: boolean;
    isLoading: boolean;
    login: (response: AuthenticationResponse) => Promise<void>;
    logout: () => void;
    updateUser: (profile: UserProfileResponse) => void;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({
    children,
}: {
    children: React.ReactNode;
}) {
    const [user, setUser] = useState<UserProfileResponse | null>(null);
    const [accessToken, setAccessToken] = useState<string | null>(null);
    const [isLoading, setIsLoading] = useState(true);

    const clearSession = useCallback(() => {
        window.sessionStorage.removeItem(ACCESS_TOKEN_KEY);
        setApiAccessToken(null);
        setAccessToken(null);
        setUser(null);
        setIsLoading(false);
    }, []);

    useEffect(() => {
        let active = true;
        const token = window.sessionStorage.getItem(ACCESS_TOKEN_KEY);

        const handleUnauthorized = () => {
            if (active) clearSession();
        };

        window.addEventListener(UNAUTHORIZED_EVENT, handleUnauthorized);

        if (!token) {
            Promise.resolve().then(() => {
                if (active) setIsLoading(false);
            });
            return () => {
                active = false;
                window.removeEventListener(
                    UNAUTHORIZED_EVENT,
                    handleUnauthorized,
                );
            };
        }

        setApiAccessToken(token);

        void getCurrentUser()
            .then((profile) => {
                if (active) {
                    setAccessToken(token);
                    setUser(profile);
                }
            })
            .catch(() => {
                if (active) clearSession();
            })
            .finally(() => {
                if (active) setIsLoading(false);
            });

        return () => {
            active = false;
            window.removeEventListener(
                UNAUTHORIZED_EVENT,
                handleUnauthorized,
            );
        };
    }, [clearSession]);

    const login = useCallback(
        async (response: AuthenticationResponse) => {
            setIsLoading(true);
            window.sessionStorage.setItem(
                ACCESS_TOKEN_KEY,
                response.accessToken,
            );
            setAccessToken(response.accessToken);
            setApiAccessToken(response.accessToken);

            try {
                const profile = await getCurrentUser();
                setUser(profile);
            } catch (error) {
                clearSession();
                throw error;
            } finally {
                setIsLoading(false);
            }
        },
        [clearSession],
    );

    const logout = useCallback(() => {
        clearSession();
    }, [clearSession]);

    const updateUser = useCallback((profile: UserProfileResponse) => {
        setUser(profile);
    }, []);

    const value = useMemo(
        () => ({
            user,
            accessToken,
            isAuthenticated: Boolean(user && accessToken),
            isLoading,
            login,
            logout,
            updateUser,
        }),
        [user, accessToken, isLoading, login, logout, updateUser],
    );

    return (
        <AuthContext.Provider value={value}>
            {children}
        </AuthContext.Provider>
    );
}

export function useAuth() {
    const context = useContext(AuthContext);

    if (!context) {
        throw new Error("useAuth must be used within an AuthProvider.");
    }

    return context;
}
