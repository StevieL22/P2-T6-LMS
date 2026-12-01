import { describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";

import RatingSummary from "@/components/molecules/RatingSummary/RatingSummary";
import ReviewCard from "@/components/molecules/ReviewCard/ReviewCard";
import type { Review } from "@/types/review";

const review: Review = {
    reviewId: 1,
    enrollmentId: 10,
    rating: 4,
    comment: "Great course",
    status: "APPROVED",
    createdAt: "2026-11-20T12:00:00.000Z",
    updatedAt: "2026-11-20T12:00:00.000Z",
};

describe("ReviewCard (molecule)", () => {
    test("shows rating, date and comment", () => {
        render(<ReviewCard review={review} />);
        expect(screen.getByRole("img", { name: "4 out of 5 stars" })).toBeInTheDocument();
        expect(screen.getByText("Nov 20, 2026")).toBeInTheDocument();
        expect(screen.getByText("Great course")).toBeInTheDocument();
    });

    test("shows a placeholder when there is no comment", () => {
        render(<ReviewCard review={{ ...review, comment: null }} />);
        expect(screen.getByText("No written comment")).toBeInTheDocument();
    });
});

describe("RatingSummary (molecule)", () => {
    test("shows average and review count", () => {
        render(<RatingSummary summary={{ courseId: 1, averageRating: 4.3, reviewCount: 3 }} />);
        expect(screen.getByText("4.3")).toBeInTheDocument();
        expect(screen.getByText("(3 reviews)")).toBeInTheDocument();
    });

    test("uses singular for one review", () => {
        render(<RatingSummary summary={{ courseId: 1, averageRating: 5, reviewCount: 1 }} />);
        expect(screen.getByText("(1 review)")).toBeInTheDocument();
    });

    test("shows an empty state with no reviews", () => {
        render(<RatingSummary summary={{ courseId: 1, averageRating: 0, reviewCount: 0 }} />);
        expect(screen.getByText("No reviews yet")).toBeInTheDocument();
    });
});
