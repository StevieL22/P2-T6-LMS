-- M5 Assessment Management
-- Adds what the V1 assessment tables are missing: quiz lifecycle (status), soft delete, audit
-- columns, question type, and the grading details of each attempt.
-- Only ADDs columns/constraints; V1 itself is never changed. Runs after V5 (version 5.1).
-- All numbers are bigint, like V1, so every number in the Java entities is a Long.

-- 1. assessment: lifecycle, soft delete, audit
ALTER TABLE monolith.assessment
    ADD COLUMN description  varchar(2000),
    ADD COLUMN status       varchar(20) NOT NULL DEFAULT 'DRAFT',
    ADD COLUMN is_active    boolean     NOT NULL DEFAULT true,
    ADD COLUMN published_at timestamptz,
    ADD COLUMN created_by   bigint REFERENCES monolith."user"(user_id),
    ADD COLUMN updated_by   bigint REFERENCES monolith."user"(user_id),
    ADD CONSTRAINT assessment_status_check CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'));

-- 2. question: type (both MVP types have exactly one correct option)
ALTER TABLE monolith.question
    ADD COLUMN question_type varchar(20) NOT NULL DEFAULT 'SINGLE_CHOICE',
    ADD CONSTRAINT question_type_check CHECK (question_type IN ('SINGLE_CHOICE', 'TRUE_FALSE'));

-- 3. attempt: attempt number, points and pass/fail
--    The UNIQUE key stops a double-clicked "Submit" from creating two attempt #1s,
--    so the max-attempts rule cannot be bypassed.
ALTER TABLE monolith.attempt
    ADD COLUMN attempt_number bigint  NOT NULL CHECK (attempt_number > 0),
    ADD COLUMN earned_points  bigint  NOT NULL,
    ADD COLUMN total_points   bigint  NOT NULL CHECK (total_points > 0),
    ADD COLUMN passed         boolean NOT NULL,
    ADD CONSTRAINT attempt_number_unique UNIQUE (assessment_id, user_id, attempt_number),
    ADD CONSTRAINT attempt_points_check CHECK (earned_points BETWEEN 0 AND total_points),
    ADD CONSTRAINT attempt_status_check CHECK (status IN ('SUBMITTED'));

-- 4. attempt_answer: grading result per question, so history never needs re-grading
ALTER TABLE monolith.attempt_answer
    ADD COLUMN is_correct     boolean NOT NULL,
    ADD COLUMN points_awarded bigint  NOT NULL CHECK (points_awarded >= 0);

-- 5. Indexes for the lookups the API makes
CREATE INDEX idx_assessment_course_active ON monolith.assessment (course_id, is_active);
CREATE INDEX idx_attempt_assessment_user  ON monolith.attempt (assessment_id, user_id);
