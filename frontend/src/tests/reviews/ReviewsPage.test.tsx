import { beforeEach, describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import ReviewsPage from "@/app/reviews/page";
import api from "@/services/api";
import { resetReviewMocks } from "@/services/mocks/reviews.mock";

jest.mock("@/services/api", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn() },
}));

beforeEach(() => {
    process.env.NEXT_PUBLIC_USE_MOCKS = "true";
    resetReviewMocks();
    jest.clearAllMocks();
});

async function chooseCourse(title: string) {
    await userEvent.selectOptions(screen.getByLabelText("Course"), title);
}

describe("Reviews page", () => {
    test("shows the summary and approved reviews for the first course", async () => {
        render(<ReviewsPage />);

        expect(await screen.findByText("(4 reviews)")).toBeInTheDocument();
        const list = screen.getByRole("region", { name: "Learner reviews" });
        expect(within(list).getAllByRole("article")).toHaveLength(4);
        expect(screen.getByText(/You already reviewed this course/)).toHaveTextContent("approved");
    });

    test("lets the learner review a completed course", async () => {
        render(<ReviewsPage />);
        await screen.findByText("(4 reviews)");

        await chooseCourse("Spring Boot REST APIs");
        await screen.findByRole("form", { name: "Review form" });

        await userEvent.click(screen.getByRole("radio", { name: "4 stars" }));
        await userEvent.click(screen.getByRole("button", { name: "Submit review" }));

        expect(await screen.findByRole("status")).toHaveTextContent("once an admin approves it");
    });

    test("tells the learner to finish an unfinished course", async () => {
        render(<ReviewsPage />);
        await screen.findByText("(4 reviews)");

        await chooseCourse("React with Next.js");

        expect(await screen.findByText("Finish this course to leave a review.")).toBeInTheDocument();
    });

    test("shows an error when reviews cannot load", async () => {
        process.env.NEXT_PUBLIC_USE_MOCKS = "false";
        jest.mocked(api.get).mockRejectedValue(new Error("down"));
        render(<ReviewsPage />);

        expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong");
    });
});
