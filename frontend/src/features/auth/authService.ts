// Login call. The auth endpoint belongs to M1 (Identity); the path and response
// shape below are assumptions until M1 publishes the contract.
import axios from "axios";
import api from "@/services/api";

export const TOKEN_STORAGE_KEY = "accessToken";
export const LOGIN_PATH = "/api/v1/auth/login";

export interface LoginResponse {
  accessToken: string;
  tokenType?: string;
  expiresIn?: number;
}

export const DEMO_ACCOUNTS = {
  learner: { username: "learner", password: "Learner@123" },
  trainer: { username: "trainer", password: "Trainer@123" },
  admin: { username: "admin", password: "Admin@123" },
} as const;

export type DemoRole = keyof typeof DEMO_ACCOUNTS;

export function isDemoRole(value: string | null | undefined): value is DemoRole {
  return value === "learner" || value === "trainer" || value === "admin";
}

export async function login(usernameOrEmail: string, password: string): Promise<LoginResponse> {
  try {
    const { data } = await api.post<LoginResponse>(LOGIN_PATH, { usernameOrEmail, password });
    if (typeof window !== "undefined" && data?.accessToken) {
      window.localStorage.setItem(TOKEN_STORAGE_KEY, data.accessToken);
    }
    return data;
  } catch (err) {
    if (axios.isAxiosError(err)) {
      if (!err.response) throw new Error("Can't reach the server. Check that the backend is running.");
      if (err.response.status === 401 || err.response.status === 400) {
        throw new Error("Incorrect username or password.");
      }
      const message = (err.response.data as { message?: string } | undefined)?.message;
      throw new Error(message || "Sign in failed. Please try again.");
    }
    throw new Error("Sign in failed. Please try again.");
  }
}
