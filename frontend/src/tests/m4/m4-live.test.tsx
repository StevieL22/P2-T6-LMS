import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";

process.env.NEXT_PUBLIC_M4_MOCK = "false";

jest.mock("@/services/api", () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn(), patch: jest.fn() },
}));

import api from "@/services/api";
import { getMyEnrolments } from "@/services/m4Api";
import { M4ApiError } from "@/services/m4Errors";
import { ErrorAlert } from "@/components/m4/Ui";

const mocked = api as unknown as { get: jest.Mock };

beforeEach(() => {
  window.localStorage.clear();
  window.sessionStorage.clear();
  mocked.get.mockReset();
});

describe("live M4 API integration", () => {
  test("uses the shared authenticated API client and does not own token storage", async () => {
    mocked.get.mockResolvedValue({
      data: { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 },
    });

    await getMyEnrolments();

    expect(mocked.get).toHaveBeenCalledWith("/api/v1/enrolments/me", {
      params: { page: 0, size: 20 },
    });
    expect(window.localStorage.getItem("accessToken")).toBeNull();
  });

  test("401 errors direct users to the M1 authentication page", () => {
    render(<ErrorAlert error={new M4ApiError(401, "Please sign in again.")} />);
    expect(screen.getByRole("link", { name: "Sign in" })).toHaveAttribute("href", "/auth");
  });
});
