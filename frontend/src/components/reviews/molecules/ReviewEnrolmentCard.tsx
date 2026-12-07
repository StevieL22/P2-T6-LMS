import Link from "next/link";

import { formatReviewDate, reviewUi } from "@/components/reviews/review-ui";
import type { EligibleEnrolment } from "@/types/review";

/**
 * Molecule: one course on the learner home. Completed and not reviewed -> "Write a review" button that opens
 * the form with the course already chosen. In progress -> greyed out, no button, explains why (the 403 case).
 */
export default function ReviewEnrolmentCard({ enrolment }: { enrolment: EligibleEnrolment }) {
    const inProgress = enrolment.enrolmentStatus !== "COMPLETED";
    return (
        <article aria-label={enrolment.courseName}
                 className={`${reviewUi.card} flex flex-col justify-between gap-4 ${inProgress ? "opacity-60" : ""}`}>
            <div>
                <h3 className="text-base font-semibold text-[#172554]">{enrolment.courseName}</h3>
                <p className={reviewUi.muted}>Trainer: {enrolment.trainerName}</p>
                <p className={reviewUi.muted}>
                    {inProgress ? "In progress" : `Completed ${formatReviewDate(enrolment.completedAt)}`}
                </p>
            </div>
            {inProgress ? (
                <p className="rounded-lg bg-slate-100 px-3 py-2 text-sm text-[#6d7688]">Finish the course to leave a review</p>
            ) : (
                <Link href={`/reviews/new?enrolmentId=${enrolment.enrolmentId}`} className={reviewUi.primaryButton}>
                    Write a review
                </Link>
            )}
        </article>
    );
}
