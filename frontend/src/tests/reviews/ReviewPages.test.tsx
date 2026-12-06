import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { act, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import type { ReactNode } from "react";

import CourseReviewsPage from "@/app/reviews/course/[courseId]/page";
import ReviewsLayout from "@/app/reviews/layout";
import ModerationPage from "@/app/reviews/moderation/page";
import NewReviewPage from "@/app/reviews/new/page";
import ReviewsHomePage from "@/app/reviews/page";
import TrainerCourseFeedbackPage from "@/app/reviews/trainer/[courseId]/page";
import TrainerFeedbackPage from "@/app/reviews/trainer/page";
import { DEMO_VIEWERS, mockApproveReview, resetReviewMocks, setMockViewer } from "@/services/mocks/reviews.mock";
import type { RoleName } from "@/types/auth";

import { authState, nav, resetTestState, router } from "./review-test-utils";

jest.mock("next/navigation", () => ({
    useRouter: () => jest.requireActual<typeof import("./review-test-utils")>("./review-test-utils").router,
    usePathname: () => jest.requireActual<typeof import("./review-test-utils")>("./review-test-utils").nav.pathname,
    useSearchParams: () => jest.requireActual<typeof import("./review-test-utils")>("./review-test-utils").nav.search,
    useParams: () => jest.requireActual<typeof import("./review-test-utils")>("./review-test-utils").nav.params,
}));
jest.mock("@/contexts/AuthContext", () => ({
    useAuth: () => jest.requireActual<typeof import("./review-test-utils")>("./review-test-utils").authState,
}));

function viewAs(role: RoleName) {
    window.sessionStorage.setItem("m5-reviews-view-as", role);
}

function renderPage(page: ReactNode) {
    return render(<ReviewsLayout>{page}</ReviewsLayout>);
}

beforeEach(() => {
    resetTestState();
    process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    resetReviewMocks();
});

describe("learner home (mock mode)", () => {
    test("lists courses to review, greys out the one in progress, and shows the demo controls", async () => {
        renderPage(<ReviewsHomePage />);
        const toReview = await screen.findByRole("region", { name: "Courses you can review" });
        expect(within(toReview).getByRole("article", { name: "Java Fundamentals" })).toBeInTheDocument();
        expect(within(toReview).getByRole("article", { name: "React Basics" })).toBeInTheDocument();
        expect(within(toReview).getAllByRole("link", { name: "Write a review" })).toHaveLength(2);
        const inProgress = screen.getByRole("region", { name: "Still in progress" });
        expect(within(inProgress).getByText("Finish the course to leave a review")).toBeInTheDocument();
        expect(screen.getByText("You haven't written any reviews yet.")).toBeInTheDocument();
        expect(screen.getByText("Demo data")).toBeInTheDocument();
        expect(screen.getByTestId("signed-in-user")).toHaveTextContent("Leo Learner");
        expect(screen.queryByRole("button", { name: "Log out" })).not.toBeInTheDocument();
    });

    test("shows the thank-you message after a submit and lets the learner edit and delete", async () => {
        nav.search = new URLSearchParams("submitted=Java Fundamentals");
        setMockViewer(DEMO_VIEWERS.LEARNER);
        const { mockCreateReview } = jest.requireActual<typeof import("@/services/mocks/reviews.mock")>("@/services/mocks/reviews.mock");
        mockCreateReview(9201, { rating: 4, comment: "Good labs and pace" });
        renderPage(<ReviewsHomePage />);
        expect(await screen.findByText("Thanks! Your review of Java Fundamentals is pending approval.")).toBeInTheDocument();
        const card = screen.getByRole("article", { name: "My review of Java Fundamentals" });
        expect(within(card).getByText("Pending")).toBeInTheDocument();
        expect(within(card).getByText("Waiting for an admin to approve it.")).toBeInTheDocument();

        await userEvent.click(within(card).getByRole("button", { name: "Edit" }));
        await userEvent.click(within(card).getByRole("radio", { name: "2 stars" }));
        await userEvent.click(within(card).getByRole("button", { name: "Save changes" }));
        expect(await screen.findByText("Your changes were saved. The review is pending approval again.")).toBeInTheDocument();

        const updated = await screen.findByRole("article", { name: "My review of Java Fundamentals" });
        await userEvent.click(within(updated).getByRole("button", { name: "Delete" }));
        await userEvent.click(within(updated).getByRole("button", { name: "Keep it" }));
        await userEvent.click(within(updated).getByRole("button", { name: "Delete" }));
        await userEvent.click(within(updated).getByRole("button", { name: "Yes, delete" }));
        expect(await screen.findByText("Your review of Java Fundamentals was deleted.")).toBeInTheDocument();
        expect(await screen.findByText("You haven't written any reviews yet.")).toBeInTheDocument();
    });

    test("a rejected review shows the admin's reason", async () => {
        setMockViewer(DEMO_VIEWERS.LEARNER);
        const m = jest.requireActual<typeof import("@/services/mocks/reviews.mock")>("@/services/mocks/reviews.mock");
        const review = m.mockCreateReview(9203, { rating: 1, comment: "Not great at all honestly" });
        setMockViewer(DEMO_VIEWERS.ADMIN);
        m.mockRejectReview(review.reviewId, "Please explain what was wrong.");
        renderPage(<ReviewsHomePage />);
        expect(await screen.findByText("Please explain what was wrong.")).toBeInTheDocument();
        expect(screen.getByText("Rejected")).toBeInTheDocument();
    });

    test("admins and trainers are sent to their own page", async () => {
        viewAs("ADMIN");
        renderPage(<ReviewsHomePage />);
        expect(router.replace).toHaveBeenCalledWith("/reviews/moderation");
        expect(screen.getByRole("link", { name: "Open your review page" })).toBeInTheDocument();
    });
});

describe("write a review deep link /reviews/new?enrolmentId=N", () => {
    test("opens the form with the course filled in and returns to the list after submit", async () => {
        nav.search = new URLSearchParams("enrolmentId=9201");
        renderPage(<NewReviewPage />);
        expect(await screen.findByRole("heading", { name: "Java Fundamentals" })).toBeInTheDocument();
        expect(screen.getByText(/Trainer: Tara T\./)).toBeInTheDocument();
        const submit = screen.getByRole("button", { name: "Submit review" });
        expect(submit).toBeDisabled();
        await userEvent.click(screen.getByRole("radio", { name: "5 stars" }));
        await userEvent.type(screen.getByLabelText("Your review"), "Clear and practical course");
        await userEvent.click(submit);
        expect(router.push).toHaveBeenCalledWith("/reviews?submitted=Java%20Fundamentals");
    });

    test("friendly messages instead of a broken form", async () => {
        nav.search = new URLSearchParams("enrolmentId=9202");
        const { unmount } = renderPage(<NewReviewPage />);
        expect(await screen.findByText("Finish Spring Boot APIs to leave a review.")).toBeInTheDocument();
        unmount();

        nav.search = new URLSearchParams("enrolmentId=9204");
        const second = renderPage(<NewReviewPage />);
        expect(await screen.findByText("We couldn't find this course in your enrolments.")).toBeInTheDocument();
        expect(screen.getByRole("link", { name: "Back to my reviews" })).toHaveAttribute("href", "/reviews");
        second.unmount();

        setMockViewer(DEMO_VIEWERS.LEARNER);
        jest.requireActual<typeof import("@/services/mocks/reviews.mock")>("@/services/mocks/reviews.mock")
            .mockCreateReview(9203, { rating: 4, comment: "Hooks explained well" });
        nav.search = new URLSearchParams("enrolmentId=9203");
        renderPage(<NewReviewPage />);
        expect(await screen.findByText("You have already reviewed React Basics.")).toBeInTheDocument();
    });

    test("the cancel button goes back", async () => {
        nav.search = new URLSearchParams("enrolmentId=9203");
        renderPage(<NewReviewPage />);
        await userEvent.click(await screen.findByRole("button", { name: "Cancel" }));
        expect(router.push).toHaveBeenCalledWith("/reviews");
    });

    test("only learners can open it", async () => {
        viewAs("TRAINER");
        renderPage(<NewReviewPage />);
        expect(await screen.findByText("Your role cannot open this page.")).toBeInTheDocument();
    });
});

describe("course reviews page", () => {
    test("summary, approved reviews, sort and the Leave a review link", async () => {
        nav.params = { courseId: "9101" };
        renderPage(<CourseReviewsPage />);
        expect(await screen.findByRole("heading", { name: "Java Fundamentals" })).toBeInTheDocument();
        expect(screen.getByTestId("average-rating")).toHaveTextContent("5.0");
        expect(screen.getByRole("article", { name: "Review by Mia M." })).toBeInTheDocument();
        expect(await screen.findByRole("link", { name: "Leave a review" })).toHaveAttribute("href", "/reviews/new?enrolmentId=9201");
        await userEvent.click(screen.getByRole("button", { name: "Lowest" }));
        expect(screen.getByRole("button", { name: "Lowest" })).toHaveAttribute("aria-pressed", "true");
    });

    test("unknown course and no link for other roles", async () => {
        viewAs("TRAINER");
        nav.params = { courseId: "1" };
        renderPage(<CourseReviewsPage />);
        expect(await screen.findByText("This course does not exist.")).toBeInTheDocument();
        expect(screen.queryByRole("link", { name: "Leave a review" })).not.toBeInTheDocument();
    });

    test("empty course", async () => {
        nav.params = { courseId: "9102" };
        renderPage(<CourseReviewsPage />);
        expect(await screen.findByText("No approved reviews yet.")).toBeInTheDocument();
    });
});

describe("admin moderation page", () => {
    test("stat cards, approve, reject with a reason and the status filter", async () => {
        viewAs("ADMIN");
        renderPage(<ModerationPage />);
        expect(await screen.findByLabelText("Pending: 3")).toBeInTheDocument();
        const noah = screen.getByRole("article", { name: "Review of Java Fundamentals by Noah N." });
        await userEvent.click(within(noah).getByRole("button", { name: "Approve" }));
        expect(await screen.findByText("Approved Noah N.'s review of Java Fundamentals.")).toBeInTheDocument();
        expect(await screen.findByLabelText("Pending: 2")).toBeInTheDocument();

        const spam = screen.getByRole("article", { name: "Review of Spring Boot APIs by Noah N." });
        await userEvent.click(within(spam).getByRole("button", { name: "Reject" }));
        await userEvent.type(within(spam).getByLabelText(/Reason/), "Advertising is not allowed");
        await userEvent.click(within(spam).getByRole("button", { name: "Confirm reject" }));
        expect(await screen.findByText("Rejected Noah N.'s review of Spring Boot APIs.")).toBeInTheDocument();

        await userEvent.click(screen.getByRole("button", { name: "Rejected" }));
        expect(await screen.findByText("Advertising is not allowed")).toBeInTheDocument();
        await userEvent.click(screen.getByRole("button", { name: "Approved" }));
        expect(await screen.findByRole("article", { name: "Review of Java Fundamentals by Mia M." })).toBeInTheDocument();
    });

    test("an action that fails shows the error on the card", async () => {
        viewAs("ADMIN");
        renderPage(<ModerationPage />);
        const mia = await screen.findByRole("article", { name: "Review of React Basics by Mia M." });
        setMockViewer(DEMO_VIEWERS.ADMIN);
        act(() => { mockApproveReview(1003); });
        await userEvent.click(within(mia).getByRole("button", { name: "Approve" }));
        expect(await within(mia).findByRole("alert")).toHaveTextContent("This review was already moderated.");
    });

    test("learners cannot open it", async () => {
        renderPage(<ModerationPage />);
        expect(await screen.findByText("Your role cannot open this page.")).toBeInTheDocument();
    });
});

describe("trainer feedback", () => {
    test("own courses only, then one course's feedback", async () => {
        viewAs("TRAINER");
        renderPage(<TrainerFeedbackPage />);
        expect(await screen.findByRole("link", { name: /Java Fundamentals: 5.0 from 1 review/ })).toHaveAttribute("href", "/reviews/trainer/9101");
        expect(screen.getByRole("link", { name: /Spring Boot APIs/ })).toBeInTheDocument();
        expect(screen.queryByRole("link", { name: /React Basics/ })).not.toBeInTheDocument();
    });

    test("course detail and the 403 for someone else's course", async () => {
        viewAs("TRAINER");
        nav.params = { courseId: "9101" };
        const { unmount } = renderPage(<TrainerCourseFeedbackPage />);
        expect(await screen.findByRole("heading", { name: "Java Fundamentals" })).toBeInTheDocument();
        await userEvent.click(screen.getByRole("button", { name: "Highest" }));
        unmount();
        nav.params = { courseId: "9103" };
        renderPage(<TrainerCourseFeedbackPage />);
        expect(await screen.findByText("You can only see feedback for your own courses.")).toBeInTheDocument();
    });

    test("admins see every course", async () => {
        viewAs("ADMIN");
        renderPage(<TrainerFeedbackPage />);
        expect(await screen.findByRole("heading", { name: "All course feedback" })).toBeInTheDocument();
        expect(screen.getByRole("link", { name: /React Basics/ })).toBeInTheDocument();
    });
});

describe("real mode (M1 login, no View-as)", () => {
    beforeEach(() => { process.env.NEXT_PUBLIC_USE_MOCKS = "false"; });

    test("signed out: the sign-in card; signed in: develop's main navigation, name, role and Log out", async () => {
        const first = renderPage(<ModerationPage />);
        expect(screen.getByRole("region", { name: "Sign in" })).toBeInTheDocument();
        expect(screen.queryByText("Demo data")).not.toBeInTheDocument();
        first.unmount();

        authState.user = { userId: 9004, firstName: "Leo", lastName: "Learner", role: "LEARNER", email: "leo@m5.demo" };
        authState.accessToken = "jwt";
        renderPage(<ModerationPage />);
        expect(screen.getByTestId("signed-in-user")).toHaveTextContent("Leo Learner");
        expect(screen.queryByRole("group", { name: "View as" })).not.toBeInTheDocument();
        expect(screen.getByText("Your role cannot open this page.")).toBeInTheDocument();
        // the shared app header from develop (AuthenticatedNav) sits above the review pages
        expect(screen.getByRole("navigation", { name: "Main navigation" })).toBeInTheDocument();
        expect(screen.getByRole("navigation", { name: "Reviews" })).toBeInTheDocument();
        expect(screen.getAllByRole("button", { name: "Log out" })).toHaveLength(1);
        await userEvent.click(screen.getByRole("button", { name: "Log out" }));
        expect(authState.logout).toHaveBeenCalled();
        expect(router.replace).toHaveBeenCalledWith("/auth");
    });
});
