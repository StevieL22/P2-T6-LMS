import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import type { ReactNode } from "react";

import ReviewsLayout from "@/app/reviews/layout";
import ReviewsHomePage from "@/app/reviews/page";
import FeedbackAnswerPage from "@/app/reviews/feedback/[requestId]/page";
import TeachingFeedbackPage from "@/app/reviews/teaching/page";
import TrainerInsightsPage from "@/app/reviews/insights/page";
import TrainerInsightDetailPage from "@/app/reviews/insights/[trainerId]/page";
import { resetReviewMocks } from "@/services/mocks/reviews.mock";
import { resetTrainerFeedbackMocks } from "@/services/mocks/review-trainer-feedback.mock";
import type { RoleName } from "@/types/auth";

import { nav, resetTestState, router } from "./review-test-utils";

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
    resetTrainerFeedbackMocks();
});

describe("learner: feedback requests", () => {
    test("the Reviews home lists open feedback requests", async () => {
        renderPage(<ReviewsHomePage />);
        const section = await screen.findByRole("region", { name: "Feedback requests" });
        const card = await within(section).findByRole("article", { name: "Feedback request for Java Fundamentals" });
        expect(within(card).getByText("Tara T.", { exact: false })).toBeInTheDocument();
        expect(within(card).getByText("Second half: tell me what to improve.")).toBeInTheDocument();
        expect(within(card).getByRole("link", { name: "Give feedback" })).toHaveAttribute("href", "/reviews/feedback/9302");
    });

    test("answering: overall required, stars per category, comment counter, then the anonymous thank-you", async () => {
        nav.params = { requestId: "9302" };
        renderPage(<FeedbackAnswerPage />);
        expect(await screen.findByRole("heading", { name: "Rate the teaching in Java Fundamentals" })).toBeInTheDocument();
        expect(screen.getByText(/anonymous to your trainer/)).toBeInTheDocument();
        const send = screen.getByRole("button", { name: "Send feedback" });
        expect(send).toBeDisabled();

        await userEvent.click(within(screen.getByRole("radiogroup", { name: "Overall" })).getByRole("radio", { name: "4 stars" }));
        await userEvent.click(within(screen.getByRole("radiogroup", { name: "Clarity" })).getByRole("radio", { name: "5 stars" }));
        await userEvent.click(within(screen.getByRole("radiogroup", { name: "Pace" })).getByRole("radio", { name: "3 stars" }));
        await userEvent.type(screen.getByLabelText("Comment (optional)"), "Great labs");
        expect(screen.getByTestId("feedback-comment-count")).toHaveTextContent("10 / 1000");
        expect(send).toBeEnabled();
        await userEvent.click(send);

        expect(await screen.findByRole("status")).toHaveTextContent("Thanks, your feedback is anonymous to your trainer.");
        expect(screen.getByRole("link", { name: "Back to my reviews" })).toHaveAttribute("href", "/reviews");
    });

    test("answered, closed or unknown requests explain themselves; server errors are shown", async () => {
        nav.params = { requestId: "9301" };
        const closed = renderPage(<FeedbackAnswerPage />);
        expect(await screen.findByText("This feedback request is closed or not for you.")).toBeInTheDocument();
        closed.unmount();

        const { mockSubmitTeachingFeedback } = jest.requireActual<typeof import("@/services/mocks/review-trainer-feedback.mock")>(
            "@/services/mocks/review-trainer-feedback.mock");
        mockSubmitTeachingFeedback(9302, { overall: 5, clarity: null, pace: null, helpfulness: null, engagement: null, comment: null });
        nav.params = { requestId: "9302" };
        renderPage(<FeedbackAnswerPage />);
        expect(await screen.findByText("You have already answered this request. Thank you!")).toBeInTheDocument();

        renderPage(<ReviewsHomePage />);
        const card = await screen.findByRole("article", { name: "Feedback request for Java Fundamentals" });
        expect(within(card).getByText("Answered - thank you")).toBeInTheDocument();
    });

    test("learners cannot open trainer results or admin insights", async () => {
        const teaching = renderPage(<TeachingFeedbackPage />);
        expect(screen.getByText("Your role cannot open this page.")).toBeInTheDocument();
        teaching.unmount();
        renderPage(<TrainerInsightsPage />);
        expect(screen.getByText("Your role cannot open this page.")).toBeInTheDocument();
    });
});

describe("trainer: My teaching feedback", () => {
    beforeEach(() => viewAs("TRAINER"));

    test("shows the 3-response threshold, anonymous results with category bars, and comments", async () => {
        renderPage(<TeachingFeedbackPage />);
        expect(await screen.findByRole("heading", { name: "My teaching feedback" })).toBeInTheDocument();

        const open = await screen.findByRole("article", { name: "Feedback request 9302" });
        expect(within(open).getByText("Waiting for more responses (0/3)")).toBeInTheDocument();
        expect(within(open).getByText("Open")).toBeInTheDocument();

        const closed = screen.getByRole("article", { name: "Feedback request 9301" });
        expect(within(closed).getByText("4.3")).toBeInTheDocument();
        expect(within(closed).getByText("4 responses")).toBeInTheDocument();
        expect(within(closed).getByLabelText("Clarity: 4.5 out of 5")).toBeInTheDocument();
        expect(within(closed).getByLabelText("Pace: 3.8 out of 5")).toBeInTheDocument();
        const comments = within(closed).getByRole("list", { name: "Anonymous comments" });
        expect(within(comments).getAllByRole("listitem")).toHaveLength(3);
        expect(closed).not.toHaveTextContent(/Mia|Noah|Pia|Raj/);
    });

    test("requests feedback on a course (validates the message) and closes an open request", async () => {
        renderPage(<TeachingFeedbackPage />);
        const spring = await screen.findByRole("article", { name: "Spring Boot APIs" });
        await userEvent.click(within(spring).getByRole("button", { name: "Request feedback" }));
        await userEvent.type(within(spring).getByLabelText("Message to learners (optional)"), "How is week 3?");
        expect(within(spring).getByTestId("request-message-count")).toHaveTextContent("14 / 500");
        await userEvent.click(within(spring).getByRole("button", { name: "Send request" }));
        expect(await screen.findByText("Feedback requested for Spring Boot APIs. Its learners have been notified."))
            .toBeInTheDocument();
        await waitFor(() => expect(within(screen.getByRole("article", { name: "Spring Boot APIs" }))
            .getByText("Feedback request open")).toBeInTheDocument());

        const java = screen.getByRole("article", { name: "Java Fundamentals" });
        await userEvent.click(within(java).getByRole("button", { name: "Close request" }));
        expect(await screen.findByText("Feedback request for Java Fundamentals closed.")).toBeInTheDocument();
        await waitFor(() => expect(within(screen.getByRole("article", { name: "Java Fundamentals" }))
            .getByRole("button", { name: "Request feedback" })).toBeInTheDocument());
    });

    test("a past close date is refused by the form, and Cancel hides it", async () => {
        renderPage(<TeachingFeedbackPage />);
        const spring = await screen.findByRole("article", { name: "Spring Boot APIs" });
        await userEvent.click(within(spring).getByRole("button", { name: "Request feedback" }));
        await userEvent.type(within(spring).getByLabelText("Close date (optional)"), "2000-01-01");
        await userEvent.click(within(spring).getByRole("button", { name: "Send request" }));
        expect(await within(spring).findByRole("alert")).toHaveTextContent("The close date must be in the future.");
        await userEvent.click(within(spring).getByRole("button", { name: "Cancel" }));
        expect(within(spring).queryByLabelText("Close date (optional)")).not.toBeInTheDocument();
    });

    test("trainers cannot open admin insights", () => {
        renderPage(<TrainerInsightsPage />);
        expect(screen.getByText("Your role cannot open this page.")).toBeInTheDocument();
    });
});

describe("admin: Trainer insights (read-only)", () => {
    beforeEach(() => viewAs("ADMIN"));

    test("table of trainers with the Needs attention badge, stat cards and filters", async () => {
        renderPage(<TrainerInsightsPage />);
        expect(await screen.findByRole("heading", { name: "Trainer insights" })).toBeInTheDocument();
        const table = await screen.findByRole("table", { name: "Trainer insights" });
        const rows = within(table).getAllByRole("row").slice(1);
        expect(rows).toHaveLength(2);
        expect(within(rows[0]).getByRole("link", { name: "Omar Okafor" })).toHaveAttribute("href", "/reviews/insights/9003");
        expect(within(rows[0]).getByText("Needs attention")).toBeInTheDocument();
        expect(within(rows[0]).getByLabelText("Overall average 2.7")).toBeInTheDocument();
        expect(within(rows[1]).queryByText("Needs attention")).not.toBeInTheDocument();
        expect(screen.getByLabelText("Needs attention: 1")).toBeInTheDocument();
        expect(screen.getByLabelText("Responses: 7")).toBeInTheDocument();
        expect(screen.queryByRole("button", { name: /delete|edit/i })).not.toBeInTheDocument();

        await userEvent.click(screen.getByLabelText("Flagged only"));
        await waitFor(() => expect(within(screen.getByRole("table", { name: "Trainer insights" })).getAllByRole("row")).toHaveLength(2));

        await userEvent.click(screen.getByLabelText("Flagged only"));
        await userEvent.selectOptions(await screen.findByLabelText("Course"), "9101");
        await waitFor(() => expect(within(screen.getByRole("table", { name: "Trainer insights" })).getByText("Tara Trainer")).toBeInTheDocument());
        expect(within(screen.getByRole("table", { name: "Trainer insights" })).queryByText("Omar Okafor")).not.toBeInTheDocument();

        await userEvent.type(screen.getByLabelText("From"), "2026-12-02");
        await userEvent.type(screen.getByLabelText("To"), "2026-12-01");
        expect(await screen.findByRole("alert")).toHaveTextContent("'From' must be on or before 'To'.");
    });

    test("detail shows every answer with the learner's name", async () => {
        nav.params = { trainerId: "9003" };
        renderPage(<TrainerInsightDetailPage />);
        expect(await screen.findByRole("heading", { name: "Omar Okafor" })).toBeInTheDocument();
        expect(screen.getByText("Needs attention")).toBeInTheDocument();
        const table = screen.getByRole("table", { name: "Answers to request 9303" });
        expect(within(table).getByText("Leo Learner")).toBeInTheDocument();
        expect(within(table).getByText("leo.learner@m5.demo")).toBeInTheDocument();
        expect(within(table).getByText("Too fast, and questions in chat were ignored.")).toBeInTheDocument();
        expect(screen.getByText(/read-only/i)).toBeInTheDocument();
    });

    test("unknown trainer shows the error", async () => {
        nav.params = { trainerId: "1" };
        renderPage(<TrainerInsightDetailPage />);
        expect(await screen.findByRole("alert")).toHaveTextContent("Trainer 1 was not found");
        expect(router.push).not.toHaveBeenCalled();
    });
});
