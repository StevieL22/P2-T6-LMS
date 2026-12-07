-- M5 Reviews & Learner Feedback
-- Adds admin moderation and soft delete to monolith.review.
-- NOTE: confirm the version number (V2) with the team before merging; two migrations
--       with the same version number will stop the app from starting.

ALTER TABLE monolith.review
    ADD COLUMN status       varchar     NOT NULL DEFAULT 'PENDING',
    ADD COLUMN is_active    boolean     NOT NULL DEFAULT true,
    ADD COLUMN moderated_by bigint      REFERENCES monolith."user"(user_id),
    ADD COLUMN moderated_at timestamptz;

ALTER TABLE monolith.review
    ADD CONSTRAINT review_status_check CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'));

-- Rating summaries and course review lists filter on these
CREATE INDEX idx_review_status_active ON monolith.review (status, is_active);
