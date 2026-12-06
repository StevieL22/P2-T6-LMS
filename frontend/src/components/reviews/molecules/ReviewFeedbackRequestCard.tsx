import Link from "next/link";

import { formatReviewDate, reviewUi } from "@/components/reviews/review-ui";
import type { LearnerFeedbackRequest } from "@/types/review-trainer-feedback";

/** Molecule: an open trainer feedback request on the learner's Reviews home. */
export default function ReviewFeedbackRequestCard({ request }: { request: LearnerFeedbackRequest }) {
    return (
        <article aria-label={`Feedback request for ${request.courseName}`} className={`${reviewUi.card} flex flex-col gap-2`}>
            <h3 className="font-semibold text-primary">{request.courseName}</h3>
            <p className={reviewUi.muted}>Trainer: {request.trainerName}</p>
            {request.message && <p className="text-sm italic text-text-secondary">{request.message}</p>}
            {request.closesAt && <p className={reviewUi.muted}>Open until {formatReviewDate(request.closesAt)}</p>}
            <div className="mt-auto pt-2">
                {request.answered ? (
                    <p className="text-sm font-semibold text-success">Answered - thank you</p>
                ) : (
                    <Link href={`/reviews/feedback/${request.requestId}`} className={reviewUi.primaryButton}>Give feedback</Link>
                )}
            </div>
        </article>
    );
}
