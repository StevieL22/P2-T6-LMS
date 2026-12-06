import { describe, test, expect, beforeEach } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

const mockPush = jest.fn();
let mockSearch = new URLSearchParams();
jest.mock("next/navigation", () => ({
  useRouter: () => ({ push: mockPush }),
  useSearchParams: () => mockSearch,
}));

const mockPost = jest.fn<Promise<unknown>, unknown[]>();
jest.mock("@/services/api", () => ({ __esModule: true, default: { post: (...a: unknown[]) => mockPost(...a) } }));

import Home from "@/app/page";
import { LoginForm } from "@/features/auth/LoginForm";

describe("Home page", () => {
  test("shows the hero, stats and role cards", () => {
    render(<Home />);
    expect(screen.getByRole("heading", { level: 1 })).toHaveTextContent("High-Performance Learning");
    expect(screen.getByText("Test Coverage")).toBeInTheDocument();
    expect(screen.getByText("Sign in as Trainer (trainer/Trainer@123)").closest("a")).toHaveAttribute("href", "/login?role=trainer");
  });
});

describe("Login form", () => {
  beforeEach(() => {
    mockPush.mockReset();
    mockPost.mockReset();
    mockSearch = new URLSearchParams();
    window.localStorage.clear();
  });

  test("demo buttons fill in the credentials", async () => {
    render(<LoginForm />);
    await userEvent.click(screen.getByRole("button", { name: "Admin" }));
    expect(screen.getByLabelText("Username or Email")).toHaveValue("admin");
    expect(screen.getByLabelText("Password")).toHaveValue("Admin@123");
  });

  test("?role=learner preselects the learner account", () => {
    mockSearch = new URLSearchParams("role=learner");
    render(<LoginForm />);
    expect(screen.getByLabelText("Username or Email")).toHaveValue("learner");
  });

  test("asks for both fields before calling the backend", async () => {
    render(<LoginForm />);
    await userEvent.click(screen.getByRole("button", { name: "Sign In" }));
    expect(screen.getByRole("alert")).toHaveTextContent("Enter your username or email and password.");
    expect(mockPost).not.toHaveBeenCalled();
  });

  test("stores the token and goes home on success", async () => {
    mockPost.mockResolvedValue({ data: { accessToken: "abc.def.ghi" } });
    render(<LoginForm />);
    await userEvent.click(screen.getByRole("button", { name: "Trainer" }));
    await userEvent.click(screen.getByRole("button", { name: "Sign In" }));
    expect(mockPost).toHaveBeenCalledWith("/api/v1/auth/login", { usernameOrEmail: "trainer", password: "Trainer@123" });
    expect(window.localStorage.getItem("accessToken")).toBe("abc.def.ghi");
    expect(mockPush).toHaveBeenCalledWith("/");
  });

  test("shows a friendly message when the backend is down", async () => {
    mockPost.mockRejectedValue(Object.assign(new Error("Network Error"), { isAxiosError: true }));
    render(<LoginForm />);
    await userEvent.click(screen.getByRole("button", { name: "Learner" }));
    await userEvent.click(screen.getByRole("button", { name: "Sign In" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Can't reach the server");
  });
});
