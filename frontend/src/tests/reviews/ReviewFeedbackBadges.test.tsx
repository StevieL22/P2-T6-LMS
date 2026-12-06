import { describe, expect, test } from "@jest/globals";
import "@testing-library/jest-dom/jest-globals";
import { render, screen } from "@testing-library/react";

import ReviewCategoryBar from "@/components/reviews/atoms/ReviewCategoryBar";
import { ReviewRequestStatusPill, ReviewTrendBadge } from "@/components/reviews/molecules/ReviewFeedbackBadges";

describe("trainer feedback badges", () => {
    test("trend arrow: up, down, same and none", () => {
        render(<>
            <ReviewTrendBadge trend="UP" delta={0.8} />
            <ReviewTrendBadge trend="DOWN" delta={-1.2} />
            <ReviewTrendBadge trend="SAME" delta={0} />
            <ReviewTrendBadge trend="NONE" delta={null} />
        </>);
        expect(screen.getByLabelText("Up 0.8 on the previous request")).toHaveTextContent("▲ +0.8");
        expect(screen.getByLabelText("Down 1.2 on the previous request")).toHaveTextContent("▼ -1.2");
        expect(screen.getByLabelText("Same as the previous request")).toBeInTheDocument();
        expect(screen.getByLabelText("No trend yet")).toBeInTheDocument();
    });

    test("request status and an unanswered category", () => {
        render(<>
            <ReviewRequestStatusPill status="OPEN" />
            <ReviewRequestStatusPill status="CLOSED" />
            <ReviewCategoryBar label="Pace" value={null} />
        </>);
        expect(screen.getByText("Open")).toBeInTheDocument();
        expect(screen.getByText("Closed")).toBeInTheDocument();
        expect(screen.getByLabelText("Pace: no answers")).toHaveTextContent("-");
    });
});
