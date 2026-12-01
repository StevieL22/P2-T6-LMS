import { describe, expect, jest, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import ReviewForm from "@/components/organisms/ReviewForm/ReviewForm";
import { MockApiError } from "@/services/mocks/reviews.mock";

describe("ReviewForm (organism)", () => {
    test("requires a star rating before submitting", async () => {
        const onSubmit = jest.fn<() => Promise<void>>();
        render(<ReviewForm courseTitle="Java Fundamentals" onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole("button", { name: "Submit review" }));

        expect(screen.getByRole("alert")).toHaveTextContent("Please choose a rating from 1 to 5 stars.");
        expect(onSubmit).not.toHaveBeenCalled();
    });

    test("submits the rating and trimmed comment", async () => {
        const onSubmit = jest.fn<() => Promise<void>>().mockResolvedValue(undefined);
        render(<ReviewForm courseTitle="Java Fundamentals" onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole("radio", { name: "4 stars" }));
        await userEvent.type(screen.getByLabelText("Comment (optional)"), "  Very useful  ");
        await userEvent.click(screen.getByRole("button", { name: "Submit review" }));

        expect(onSubmit).toHaveBeenCalledWith({ rating: 4, comment: "Very useful" });
        expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    });

    test("shows the API message when submitting fails", async () => {
        const onSubmit = jest.fn<() => Promise<void>>().mockRejectedValue(
            new MockApiError(409, "This enrollment has already been reviewed"),
        );
        render(<ReviewForm courseTitle="Java Fundamentals" onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole("radio", { name: "5 stars" }));
        await userEvent.click(screen.getByRole("button", { name: "Submit review" }));

        expect(await screen.findByRole("alert")).toHaveTextContent("already been reviewed");
        expect(screen.getByRole("button", { name: "Submit review" })).toBeEnabled();
    });

    test("blocks comments longer than 2000 characters", async () => {
        const onSubmit = jest.fn<() => Promise<void>>();
        render(<ReviewForm courseTitle="Java Fundamentals" onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole("radio", { name: "3 stars" }));
        fireEvent.change(screen.getByLabelText("Comment (optional)"), { target: { value: "a".repeat(2001) } });
        await userEvent.click(screen.getByRole("button", { name: "Submit review" }));

        expect(screen.getByRole("alert")).toHaveTextContent("at most 2000 characters");
        expect(screen.getByText("2001/2000")).toHaveClass("text-red-600");
        expect(onSubmit).not.toHaveBeenCalled();
    });

    test("disables the button while submitting", async () => {
        let finish: () => void = () => undefined;
        const onSubmit = jest.fn(() => new Promise<void>((resolve) => { finish = resolve; }));
        render(<ReviewForm courseTitle="Java Fundamentals" onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole("radio", { name: "5 stars" }));
        await userEvent.click(screen.getByRole("button", { name: "Submit review" }));

        expect(screen.getByRole("button", { name: "Submitting..." })).toBeDisabled();
        finish();
        await waitFor(() => expect(screen.getByRole("button", { name: "Submit review" })).toBeEnabled());
    });
});
