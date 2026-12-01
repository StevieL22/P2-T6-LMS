import { describe, expect, jest, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import StarRating from "@/components/atoms/StarRating/StarRating";

describe("StarRating (atom)", () => {
    test("read-only mode describes the rating for screen readers", () => {
        render(<StarRating value={4} />);
        expect(screen.getByRole("img", { name: "4 out of 5 stars" })).toBeInTheDocument();
        expect(screen.queryByRole("radio")).not.toBeInTheDocument();
    });

    test("interactive mode reports the clicked star", async () => {
        const onChange = jest.fn<(rating: number) => void>();
        render(<StarRating value={2} onChange={onChange} label="Your rating" />);

        expect(screen.getByRole("radiogroup", { name: "Your rating" })).toBeInTheDocument();
        expect(screen.getByRole("radio", { name: "2 stars" })).toHaveAttribute("aria-checked", "true");

        await userEvent.click(screen.getByRole("radio", { name: "5 stars" }));
        expect(onChange).toHaveBeenCalledWith(5);
    });

    test("uses singular label for one star", () => {
        render(<StarRating value={0} onChange={jest.fn()} size="sm" />);
        expect(screen.getByRole("radio", { name: "1 star" })).toBeInTheDocument();
    });
});
