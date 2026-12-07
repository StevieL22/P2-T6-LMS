import { describe, expect, test } from "@jest/globals";

const mockRedirect = jest.fn();
jest.mock("next/navigation", () => ({
  redirect: (href: string) => mockRedirect(href),
}));

import Home from "@/app/page";
import LoginPage from "@/app/login/page";
import RegisterPage from "@/app/register/page";
import TrainerDashboard from "@/app/(protected)/trainer/page";
import LearnerDashboard from "@/app/(protected)/learner/page";

describe("authentication entry routes", () => {
  test("the root route opens the shared authentication page", () => {
    Home();
    expect(mockRedirect).toHaveBeenCalledWith("/auth");
  });

  test("the legacy login route redirects to the shared authentication page", () => {
    mockRedirect.mockClear();
    LoginPage();
    expect(mockRedirect).toHaveBeenCalledWith("/auth");
  });

  test("registration opens the shared authentication page in registration mode", () => {
    const page = RegisterPage();
    expect(page.props.initialMode).toBe("register");
  });

  test("trainer and learner entry routes open their functional course pages", () => {
    mockRedirect.mockClear();
    TrainerDashboard();
    expect(mockRedirect).toHaveBeenCalledWith("/trainer/courses");

    mockRedirect.mockClear();
    LearnerDashboard();
    expect(mockRedirect).toHaveBeenCalledWith("/learner/learning");
  });
});
