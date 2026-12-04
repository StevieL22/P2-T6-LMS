-- M5 Assessment Management - step 2b
-- 1. A CLOSED status (still visible to learners for results, no new attempts).
-- 2. Timing set by the trainer per quiz: an optional time limit and an optional due date.
-- 3. Two-phase attempts: an attempt is STARTED (start time + deadline recorded), then SUBMITTED.
--    This is what lets the server enforce the time limit, instead of trusting a browser timer.
-- V5_1 is already applied, so it is never edited; this migration changes it with new statements.

-- 1 + 2. assessment ---------------------------------------------------------------------------
ALTER TABLE monolith.assessment DROP CONSTRAINT assessment_status_check;

ALTER TABLE monolith.assessment
    ADD CONSTRAINT assessment_status_check CHECK (status IN ('DRAFT', 'PUBLISHED', 'CLOSED', 'ARCHIVED')),
    -- NULL = no time limit; otherwise 1 minute to 10 hours
    ADD COLUMN time_limit_minutes bigint CHECK (time_limit_minutes BETWEEN 1 AND 600),
    -- NULL = no due date; after it, no new attempts (acts like CLOSED)
    ADD COLUMN due_at timestamptz;

-- 3. attempt ----------------------------------------------------------------------------------
ALTER TABLE monolith.attempt DROP CONSTRAINT attempt_status_check;

ALTER TABLE monolith.attempt
    ADD COLUMN started_at  timestamptz NOT NULL DEFAULT now(),
    -- started_at + time limit, fixed when the attempt starts (NULL = no limit).
    -- Freezing it means a trainer changing the limit later never moves a running attempt's deadline.
    ADD COLUMN deadline_at timestamptz,
    -- An IN_PROGRESS attempt has no result yet
    ALTER COLUMN earned_points DROP NOT NULL,
    ALTER COLUMN total_points  DROP NOT NULL,
    ALTER COLUMN passed        DROP NOT NULL,
    ADD CONSTRAINT attempt_status_check CHECK (status IN ('IN_PROGRESS', 'SUBMITTED', 'EXPIRED')),
    -- ...but a SUBMITTED attempt must have its full result
    ADD CONSTRAINT attempt_submitted_has_result CHECK (
        status <> 'SUBMITTED'
        OR (score IS NOT NULL AND earned_points IS NOT NULL AND total_points IS NOT NULL
            AND passed IS NOT NULL AND submitted_at IS NOT NULL)),
    ADD CONSTRAINT attempt_deadline_after_start CHECK (deadline_at IS NULL OR deadline_at > started_at);

-- At most ONE open attempt per learner per quiz: two browser tabs pressing "Start" at the same
-- moment can't both succeed. A "partial" unique index only covers the rows matching the WHERE.
CREATE UNIQUE INDEX uq_attempt_one_in_progress
    ON monolith.attempt (assessment_id, user_id)
    WHERE status = 'IN_PROGRESS';
