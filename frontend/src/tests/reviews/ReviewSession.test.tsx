import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import ReviewsLayout from "@/app/reviews/layout";
import ReviewSignIn from "@/components/reviews/ReviewSignIn";
import { useReviewSession } from "@/components/reviews/ReviewSession";
import { login as loginRequest } from "@/services/auth-service";
import { resetReviewMocks, setMockViewer, DEMO_VIEWERS, mockCreateReview } from "@/services/mocks/reviews.mock";

import { authState, resetTestState } from "./review-test-utils";

jest.mock("next/navigation", () => ({
    useRouter: () => jest.requireActual<typeof import("./review-test-utils")>("./review-test-utils").router,
    usePathname: () => "/reviews",
    useSearchParams: () => new URLSearchParams(),
    useParams: () => ({}),
}));
jest.mock("@/contexts/AuthContext", () => ({
    useAuth: () => jest.requireActual<typeof import("./review-test-utils")>("./review-test-utils").authState,
}));
jest.mock("@/services/auth-service", () => ({ login: jest.fn() }));

function WhoAmI() {
    const { viewer, dataVersion } = useReviewSession();
    return <p data-testid="who">{viewer ? `${viewer.role} ${viewer.userId} v${dataVersion}` : "nobody"}</p>;
}

beforeEach(() => {
    resetTestState();
    resetReviewMocks();
});

describe("mock mode View-as", () => {
    beforeEach(() => { process.env.NEXT_PUBLIC_USE_MOCKS = "true"; });

    test("switches role, remembers it in sessionStorage, and resets demo data", async () => {
        render(<ReviewsLayout><WhoAmI /></ReviewsLayout>);
        expect(screen.getByTestId("who")).toHaveTextContent("LEARNER 9004 v0");
        await userEvent.click(screen.getByRole("button", { name: "Admin" }));
        expect(screen.getByTestId("who")).toHaveTextContent("ADMIN 9001");
        expect(window.sessionStorage.getItem("m5-reviews-view-as")).toBe("ADMIN");
        expect(screen.getByRole("link", { name: "Moderation" })).toBeInTheDocument();
        await userEvent.click(screen.getByRole("button", { name: "Trainer" }));
        expect(screen.getByRole("link", { name: "My course feedback" })).toBeInTheDocument();

        setMockViewer(DEMO_VIEWERS.LEARNER);
        mockCreateReview(9201, { rating: 5, comment: "Saved before reset" });
        await userEvent.click(screen.getByRole("button", { name: "Reset demo data" }));
        expect(screen.getByTestId("who")).toHaveTextContent("v1");
        expect(window.sessionStorage.getItem("m5-reviews-mock")).toBeNull();
    });

    test("an unknown stored role falls back to learner", () => {
        window.sessionStorage.setItem("m5-reviews-view-as", "HACKER");
        render(<ReviewsLayout><WhoAmI /></ReviewsLayout>);
        expect(screen.getByTestId("who")).toHaveTextContent("LEARNER");
    });

    test("the session hook needs the provider", () => {
        const spy = jest.spyOn(console, "error").mockImplementation(() => undefined);
        expect(() => render(<WhoAmI />)).toThrow("useReviewSession must be used inside ReviewSessionProvider");
        spy.mockRestore();
    });
});

describe("real mode sign-in uses M1's login", () => {
    beforeEach(() => { process.env.NEXT_PUBLIC_USE_MOCKS = "false"; });

    test("validates, signs in through M1 and shows M1's error message", async () => {
        const mockedLogin = loginRequest as jest.Mock;
        const response = { userId: 9004, email: "leo.learner@m5.demo", role: "LEARNER", accessToken: "jwt", tokenType: "Bearer", expiresIn: 900 };
        mockedLogin.mockResolvedValueOnce(response as never);
        render(<ReviewsLayout><ReviewSignIn /></ReviewsLayout>);

        await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
        expect(screen.getByRole("alert")).toHaveTextContent("Enter your email and password.");

        await userEvent.type(screen.getByLabelText("Email"), " leo.learner@m5.demo ");
        await userEvent.type(screen.getByLabelText("Password"), "ReviewDemo2026!");
        await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
        expect(mockedLogin).toHaveBeenCalledWith({ email: "leo.learner@m5.demo", password: "ReviewDemo2026!" });
        expect(authState.login).toHaveBeenCalledWith(response);

        mockedLogin.mockRejectedValueOnce(new Error("nope") as never);
        await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
        expect(await screen.findByRole("alert")).toHaveTextContent("Unable to sign in.");
    });

    test("explains M1's front-end-only demo accounts", async () => {
        authState.user = { userId: -1, firstName: "Demo", lastName: "Learner", role: "LEARNER", email: "demo" };
        authState.isDemo = true;
        render(<ReviewsLayout><ReviewSignIn /></ReviewsLayout>);
        expect(screen.getByText(/front-end demo account without a token/)).toBeInTheDocument();
        await userEvent.click(screen.getByRole("button", { name: "Sign out of the demo account" }));
        expect(authState.logout).toHaveBeenCalled();
    });
});
