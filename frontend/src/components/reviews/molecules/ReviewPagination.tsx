"use client";

import { reviewUi } from "@/components/reviews/review-ui";

interface ReviewPaginationProps {
    page: number;
    totalPages: number;
    onPage: (page: number) => void;
}

/** Molecule: previous / next with "Page x of y"; hidden when everything fits on one page. */
export default function ReviewPagination({ page, totalPages, onPage }: ReviewPaginationProps) {
    if (totalPages <= 1) return null;
    return (
        <nav aria-label="Pages" className="flex items-center justify-center gap-3">
            <button type="button" className={reviewUi.secondaryButton} disabled={page === 0} onClick={() => onPage(page - 1)}>
                Previous
            </button>
            <span className={reviewUi.muted}>Page {page + 1} of {totalPages}</span>
            <button type="button" className={reviewUi.secondaryButton} disabled={page + 1 >= totalPages}
                    onClick={() => onPage(page + 1)}>
                Next
            </button>
        </nav>
    );
}
