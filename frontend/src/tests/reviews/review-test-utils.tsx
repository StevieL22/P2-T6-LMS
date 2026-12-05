// Shared helpers for the M5 review tests: mocked M1 auth state and Next navigation.
import { jest } from "@jest/globals";
import type { RoleName } from "@/types/auth";

export const authState: {
    user: null | { userId: number; firstName: string; lastName: string; role: RoleName; email: string };
    accessToken: string | null;
    isDemo: boolean;
    login: jest.Mock;
    logout: jest.Mock;
} = { user: null, accessToken: null, isDemo: false, login: jest.fn(), logout: jest.fn() };

export const router = { push: jest.fn(), replace: jest.fn() };
export const nav = { pathname: "/reviews", search: new URLSearchParams(), params: {} as Record<string, string> };

export function signInAs(role: RoleName, userId = 9004) {
    authState.user = { userId, firstName: "Test", lastName: role, role, email: `${role}@m5.demo` };
    authState.accessToken = "jwt";
    authState.isDemo = false;
}

export function resetTestState() {
    authState.user = null;
    authState.accessToken = null;
    authState.isDemo = false;
    authState.login.mockReset();
    authState.logout.mockReset();
    router.push.mockReset();
    router.replace.mockReset();
    nav.pathname = "/reviews";
    nav.search = new URLSearchParams();
    nav.params = {};
    window.sessionStorage.clear();
}
