import { describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { fireEvent, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import ReviewStars from "@/components/reviews/atoms/ReviewStars";
import ReviewStatusBadge from "@/components/reviews/atoms/ReviewStatusBadge";
import ReviewPagination from "@/components/reviews/molecules/ReviewPagination";
import ReviewRatingSummary from "@/components/reviews/molecules/ReviewRatingSummary";
import ReviewEnrolmentCard from "@/components/reviews/molecules/ReviewEnrolmentCard";
import ReviewForm from "@/components/reviews/organisms/ReviewForm";
import ReviewRejectForm from "@/components/reviews/organisms/ReviewRejectForm";
import { formatReviewDate, pluralReviews } from "@/components/reviews/review-ui";
import { MockApiError } from "@/services/mocks/reviews.mock";

describe("ReviewStars", () => {
    test("display mode rounds and describes the value", () => {
        render(<ReviewStars value={4.5} />);
        expect(screen.getByRole("img", { name: "4.5 out of 5 stars" })).toBeInTheDocument();
    });

    test("picker: click, hover preview and keyboard", async () => {
        const onChange = jest.fn();
        const { rerender } = render(<ReviewStars value={0} onChange={onChange} label="Your rating" />);
        const group = screen.getByRole("radiogroup", { name: "Your rating" });
        expect(group).toBeInTheDocument();
        await userEvent.hover(screen.getByRole("radio", { name: "4 stars" }));
        expect(screen.getByText("Very good")).toBeInTheDocument();
        fireEvent.mouseLeave(group);
        expect(screen.queryByText("Very good")).not.toBeInTheDocument();
        await userEvent.click(screen.getByRole("radio", { name: "3 stars" }));
        expect(onChange).toHaveBeenLastCalledWith(3);

        rerender(<ReviewStars value={3} onChange={onChange} />);
        const three = screen.getByRole("radio", { name: "3 stars" });
        expect(three).toHaveAttribute("aria-checked", "true");
        expect(three).toHaveAttribute("tabindex", "0");
        fireEvent.keyDown(three, { key: "ArrowRight" });
        expect(onChange).toHaveBeenLastCalledWith(4);
        fireEvent.keyDown(three, { key: "ArrowLeft" });
        expect(onChange).toHaveBeenLastCalledWith(2);
        fireEvent.keyDown(three, { key: "End" });
        expect(onChange).toHaveBeenLastCalledWith(5);
        fireEvent.keyDown(three, { key: "Home" });
        expect(onChange).toHaveBeenLastCalledWith(1);
        onChange.mockClear();
        fireEvent.keyDown(three, { key: "a" });
        expect(onChange).not.toHaveBeenCalled();
    });
});

describe("small pieces", () => {
    test("status badge, dates and plural", () => {
        render(<><ReviewStatusBadge status="PENDING" /><ReviewStatusBadge status="REJECTED" /></>);
        expect(screen.getByText("Pending")).toBeInTheDocument();
        expect(screen.getByText("Rejected")).toBeInTheDocument();
        expect(formatReviewDate("2026-11-20T16:00:00Z")).toBe("20 Nov 2026");
        expect(formatReviewDate(null)).toBe("");
        expect(formatReviewDate("not a date")).toBe("");
        expect(pluralReviews(1)).toBe("1 review");
        expect(pluralReviews(2)).toBe("2 reviews");
    });

    test("rating summary shows the average and the bars", () => {
        render(<ReviewRatingSummary summary={{ courseId: 1, courseName: "Java", averageRating: 4.5, reviewCount: 2,
            ratingCounts: { "5": 1, "4": 1, "3": 0, "2": 0, "1": 0 } }} />);
        expect(screen.getByTestId("average-rating")).toHaveTextContent("4.5");
        expect(screen.getByTestId("review-count")).toHaveTextContent("2 reviews");
        expect(screen.getByLabelText("4 stars: 1")).toBeInTheDocument();
        expect(screen.getByLabelText("1 stars: 0")).toBeInTheDocument();
    });

    test("pagination hides on one page and moves between pages", async () => {
        const onPage = jest.fn();
        const { rerender, container } = render(<ReviewPagination page={0} totalPages={1} onPage={onPage} />);
        expect(container).toBeEmptyDOMElement();
        rerender(<ReviewPagination page={0} totalPages={3} onPage={onPage} />);
        expect(screen.getByRole("button", { name: "Previous" })).toBeDisabled();
        await userEvent.click(screen.getByRole("button", { name: "Next" }));
        expect(onPage).toHaveBeenCalledWith(1);
        rerender(<ReviewPagination page={2} totalPages={3} onPage={onPage} />);
        expect(screen.getByText("Page 3 of 3")).toBeInTheDocument();
        await userEvent.click(screen.getByRole("button", { name: "Previous" }));
        expect(onPage).toHaveBeenCalledWith(1);
    });

    test("enrolment card: completed has a button, in progress explains why not", () => {
        const base = { enrolmentId: 9201, courseId: 9101, courseName: "Java Fundamentals", trainerName: "Tara T.",
            completedAt: "2026-11-20T16:00:00Z", reviewId: null, reviewStatus: null };
        const { rerender } = render(<ReviewEnrolmentCard enrolment={{ ...base, enrolmentStatus: "COMPLETED", canReview: true }} />);
        expect(screen.getByRole("link", { name: "Write a review" })).toHaveAttribute("href", "/reviews/new?enrolmentId=9201");
        expect(screen.getByText("Completed 20 Nov 2026")).toBeInTheDocument();
        rerender(<ReviewEnrolmentCard enrolment={{ ...base, enrolmentStatus: "ACTIVE", completedAt: null, canReview: false }} />);
        expect(screen.queryByRole("link")).not.toBeInTheDocument();
        expect(screen.getByText("Finish the course to leave a review")).toBeInTheDocument();
    });
});

describe("ReviewForm", () => {
    test("submit is disabled until a rating is picked; comment needs 10 characters", async () => {
        const onSubmit = jest.fn(async () => undefined);
        render(<ReviewForm onSubmit={onSubmit} />);
        const submit = screen.getByRole("button", { name: "Submit review" });
        expect(submit).toBeDisabled();
        await userEvent.click(screen.getByRole("radio", { name: "4 stars" }));
        expect(submit).toBeEnabled();
        await userEvent.type(screen.getByLabelText("Your review"), "Too short");
        expect(screen.getByTestId("comment-count")).toHaveTextContent("9 / 1000");
        await userEvent.click(submit);
        expect(screen.getByText("Please write at least 10 characters.")).toBeInTheDocument();
        expect(onSubmit).not.toHaveBeenCalled();
        await userEvent.type(screen.getByLabelText("Your review"), " but fine now");
        await userEvent.click(submit);
        expect(onSubmit).toHaveBeenCalledWith({ rating: 4, comment: "Too short but fine now" });
    });

    test("shows the server's message and supports edit + cancel", async () => {
        const onSubmit = jest.fn(async () => { throw new MockApiError(409, "DUPLICATE_REVIEW", "dup"); });
        const onCancel = jest.fn();
        render(<ReviewForm initial={{ rating: 2, comment: "Existing comment text" }} submitLabel="Save changes"
                           onSubmit={onSubmit} onCancel={onCancel} />);
        await userEvent.click(screen.getByRole("button", { name: "Save changes" }));
        expect(await screen.findByRole("alert")).toHaveTextContent("You have already reviewed this course.");
        await userEvent.click(screen.getByRole("button", { name: "Cancel" }));
        expect(onCancel).toHaveBeenCalled();
    });

    test("rejects comments over the limit", async () => {
        render(<ReviewForm initial={{ rating: 3, comment: "x".repeat(1001) }} onSubmit={jest.fn(async () => undefined)} />);
        await userEvent.click(screen.getByRole("button", { name: "Submit review" }));
        expect(screen.getByText("Please keep it under 1000 characters.")).toBeInTheDocument();
    });
});

describe("ReviewRejectForm", () => {
    test("needs a reason before confirming", async () => {
        const onConfirm = jest.fn(async () => undefined);
        const onCancel = jest.fn();
        render(<ReviewRejectForm onConfirm={onConfirm} onCancel={onCancel} />);
        await userEvent.click(screen.getByRole("button", { name: "Confirm reject" }));
        expect(screen.getByText("Please give a reason of at least 5 characters.")).toBeInTheDocument();
        await userEvent.type(screen.getByLabelText(/Reason/), "  Off topic  ");
        await userEvent.click(screen.getByRole("button", { name: "Confirm reject" }));
        expect(onConfirm).toHaveBeenCalledWith("Off topic");
        await userEvent.click(screen.getByRole("button", { name: "Cancel" }));
        expect(onCancel).toHaveBeenCalled();
    });
});
