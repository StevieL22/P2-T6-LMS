import { describe, test, expect, beforeEach } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

// Real-backend mode: the M4 service calls axios instead of the sample data.
process.env.NEXT_PUBLIC_M4_MOCK = "false";
process.env.NEXT_PUBLIC_M4_DEMO_LOGIN = "true";

jest.mock("@/services/api", () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn(), patch: jest.fn() },
}));

import api from "@/services/api";
import {
  enrolInCourse,
  getCurrentRoles,
  getMyEnrolments,
  isTokenExpired,
  requestDemoToken,
  setToken,
} from "@/services/m4Api";
import { M4ApiError } from "@/services/m4Errors";
import { ErrorAlert } from "@/components/m4/Ui";
import { LoginStub } from "@/features/auth/LoginStub";

const mocked = api as unknown as Record<"get" | "post" | "patch", jest.Mock>;

function fakeJwt(payload: Record<string, unknown>): string {
  const b64 = (o: unknown) => btoa(JSON.stringify(o)).replace(/=+$/, "").replace(/\+/g, "-").replace(/\//g, "_");
  return `${b64({ alg: "HS256" })}.${b64(payload)}.sig`;
}

const inOneHour = () => Math.floor(Date.now() / 1000) + 3600;

beforeEach(() => {
  window.localStorage.clear();
  mocked.get.mockReset();
  mocked.post.mockReset();
});

describe("token handling", () => {
  test("reads roles from a live token and ignores an expired one", () => {
    setToken(fakeJwt({ userId: 9002, roles: ["LEARNER"], exp: inOneHour() }));
    expect(getCurrentRoles()).toEqual(["LEARNER"]);
    setToken(fakeJwt({ userId: 9002, roles: ["ROLE_TRAINER"], exp: 1 }));
    expect(getCurrentRoles()).toEqual([]);
  });

  test("isTokenExpired only trusts a numeric exp", () => {
    expect(isTokenExpired(fakeJwt({ exp: 1 }))).toBe(true);
    expect(isTokenExpired(fakeJwt({ exp: inOneHour() }))).toBe(false);
    expect(isTokenExpired(fakeJwt({}))).toBe(false);
    expect(isTokenExpired("garbage")).toBe(false);
  });

  test("sends the bearer token, but not an expired one", async () => {
    mocked.get.mockResolvedValue({ data: { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 } });
    const live = fakeJwt({ userId: 9002, exp: inOneHour() });
    setToken(live);
    await getMyEnrolments();
    expect(mocked.get.mock.calls[0][1]).toMatchObject({ headers: { Authorization: `Bearer ${live}` } });

    setToken(fakeJwt({ userId: 9002, exp: 1 }));
    await getMyEnrolments();
    expect(mocked.get.mock.calls[1][1]).toMatchObject({ headers: {} });
  });

  test("turns a backend error body into M4ApiError with its code", async () => {
    mocked.post.mockRejectedValue(Object.assign(new Error("409"), {
      isAxiosError: true,
      response: { status: 409, data: { code: "ENROLMENT_DUPLICATE", message: "You are already enrolled in this course." } },
    }));
    await expect(enrolInCourse(9001)).rejects.toMatchObject({ status: 409, code: "ENROLMENT_DUPLICATE" });
  });
});

describe("demo sign-in", () => {
  test("requestDemoToken stores the backend's token", async () => {
    const token = fakeJwt({ userId: 9001, roles: ["TRAINER"], exp: inOneHour() });
    mocked.post.mockResolvedValue({ data: { accessToken: token } });
    await requestDemoToken(9001, ["TRAINER"]);
    expect(mocked.post).toHaveBeenCalledWith("/api/v1/dev/m4-token", { userId: 9001, roles: ["TRAINER"] });
    expect(window.localStorage.getItem("accessToken")).toBe(token);
  });

  test("login page signs in as the demo learner", async () => {
    mocked.post.mockResolvedValue({ data: { accessToken: fakeJwt({ userId: 9002, roles: ["LEARNER"], exp: inOneHour() }) } });
    render(<LoginStub />);
    expect(screen.getByText(/not signed in/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Learner (user 9002)" }));
    expect(await screen.findByText(/token saved · roles: LEARNER/)).toBeInTheDocument();
  });
});

describe("401", () => {
  test("error alert offers a sign-in link", () => {
    render(<ErrorAlert error={new M4ApiError(401, "Please sign in again.")} />);
    expect(screen.getByRole("link", { name: "Sign in" })).toHaveAttribute("href", "/login");
  });
});
