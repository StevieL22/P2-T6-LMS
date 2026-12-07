-- M4 extends the baseline tables in place so M3 and M5 continue to use
-- monolith.enrollment and existing assessment/attempt data remains available.

UPDATE monolith.enrollment
SET status = CASE
    WHEN UPPER(COALESCE(status, '')) IN ('COMPLETED', 'COMPLETE') THEN 'COMPLETED'
    WHEN UPPER(COALESCE(status, '')) IN ('CANCELLED', 'CANCELED') THEN 'CANCELLED'
    WHEN status IS NULL OR BTRIM(status) = ''
         OR UPPER(status) IN ('ACTIVE', 'ENROLLED', 'IN_PROGRESS') THEN 'ACTIVE'
    ELSE UPPER(status)
END;

UPDATE monolith.enrollment
SET completed_at = COALESCE(completed_at, enrolled_at)
WHERE status = 'COMPLETED';

ALTER TABLE monolith.enrollment
    ALTER COLUMN status SET DEFAULT 'ACTIVE',
    ALTER COLUMN status SET NOT NULL,
    ADD COLUMN created_by bigint,
    ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now(),
    ADD CONSTRAINT ck_enrollment_status CHECK (status IN ('ACTIVE', 'COMPLETED', 'CANCELLED')),
    ADD CONSTRAINT ck_enrollment_completed_at
        CHECK (status <> 'COMPLETED' OR completed_at IS NOT NULL),
    ADD CONSTRAINT fk_enrollment_created_by
        FOREIGN KEY (created_by) REFERENCES monolith."user" (user_id);

UPDATE monolith.assessment
SET title = 'Untitled assessment' WHERE title IS NULL OR BTRIM(title) = '';
UPDATE monolith.assessment
SET passing_score = 0 WHERE passing_score IS NULL;

ALTER TABLE monolith.assessment
    ADD COLUMN description text,
    ADD COLUMN time_limit_minutes integer,
    ADD COLUMN status varchar(20) NOT NULL DEFAULT 'DRAFT',
    ADD COLUMN created_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN created_by bigint,
    ALTER COLUMN title SET NOT NULL,
    ALTER COLUMN passing_score SET DEFAULT 0,
    ALTER COLUMN passing_score SET NOT NULL,
    ADD CONSTRAINT ck_assessment_pass_mark CHECK (passing_score BETWEEN 0 AND 100),
    ADD CONSTRAINT ck_assessment_max_attempts CHECK (max_attempts IS NULL OR max_attempts > 0),
    ADD CONSTRAINT ck_assessment_time_limit CHECK (time_limit_minutes IS NULL OR time_limit_minutes > 0),
    ADD CONSTRAINT ck_assessment_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
    ADD CONSTRAINT fk_assessment_created_by
        FOREIGN KEY (created_by) REFERENCES monolith."user" (user_id);

ALTER TABLE monolith.question
    ADD COLUMN question_type varchar(30) NOT NULL DEFAULT 'SINGLE_CHOICE',
    ADD COLUMN created_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN created_by bigint;

WITH question_positions AS (
    SELECT question_id,
           ROW_NUMBER() OVER (PARTITION BY assessment_id ORDER BY position NULLS LAST, question_id) AS row_number
    FROM monolith.question
)
UPDATE monolith.question q
SET position = qp.row_number
FROM question_positions qp
WHERE qp.question_id = q.question_id;

UPDATE monolith.question
SET prompt = 'Legacy question' WHERE prompt IS NULL OR BTRIM(prompt) = '';
UPDATE monolith.question
SET points = 1 WHERE points IS NULL OR points < 1;

ALTER TABLE monolith.question
    ALTER COLUMN assessment_id SET NOT NULL,
    ALTER COLUMN prompt SET NOT NULL,
    ALTER COLUMN points SET NOT NULL,
    ALTER COLUMN position SET NOT NULL,
    ADD CONSTRAINT ck_question_type CHECK (question_type IN ('SINGLE_CHOICE', 'TRUE_FALSE')),
    ADD CONSTRAINT ck_question_points CHECK (points > 0),
    ADD CONSTRAINT uq_question_assessment_position UNIQUE (assessment_id, position),
    ADD CONSTRAINT fk_question_created_by
        FOREIGN KEY (created_by) REFERENCES monolith."user" (user_id);

ALTER TABLE monolith.question_option
    ADD COLUMN created_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN created_by bigint;

WITH option_positions AS (
    SELECT option_id,
           ROW_NUMBER() OVER (PARTITION BY question_id ORDER BY position NULLS LAST, option_id) AS row_number
    FROM monolith.question_option
)
UPDATE monolith.question_option qo
SET position = op.row_number
FROM option_positions op
WHERE op.option_id = qo.option_id;

UPDATE monolith.question_option
SET option_text = '' WHERE option_text IS NULL;
UPDATE monolith.question_option
SET is_correct = FALSE WHERE is_correct IS NULL;

ALTER TABLE monolith.question_option
    ALTER COLUMN question_id SET NOT NULL,
    ALTER COLUMN option_text SET NOT NULL,
    ALTER COLUMN is_correct SET NOT NULL,
    ALTER COLUMN position SET NOT NULL,
    ADD CONSTRAINT uq_option_question_position UNIQUE (question_id, position),
    ADD CONSTRAINT fk_option_created_by
        FOREIGN KEY (created_by) REFERENCES monolith."user" (user_id);

ALTER TABLE monolith.attempt
    ADD COLUMN enrollment_id bigint,
    ADD COLUMN attempt_number integer,
    ADD COLUMN max_score bigint,
    ADD COLUMN score_percent numeric(5, 2),
    ADD COLUMN passed boolean;

UPDATE monolith.attempt a
SET enrollment_id = e.enrollment_id
FROM monolith.assessment ass, monolith.enrollment e
WHERE e.course_id = ass.course_id
  AND e.user_id = a.user_id
  AND a.assessment_id = ass.assessment_id
  AND a.enrollment_id IS NULL;

WITH ranked_attempts AS (
    SELECT attempt_id,
           ROW_NUMBER() OVER (
               PARTITION BY assessment_id, user_id
               ORDER BY submitted_at NULLS FIRST, attempt_id
           ) AS attempt_number
    FROM monolith.attempt
)
UPDATE monolith.attempt a
SET attempt_number = ranked_attempts.attempt_number
FROM ranked_attempts
WHERE ranked_attempts.attempt_id = a.attempt_id;

UPDATE monolith.attempt
SET score = GREATEST(COALESCE(score, 0), 0),
    submitted_at = COALESCE(submitted_at, now());

UPDATE monolith.attempt a
SET max_score = GREATEST(
        COALESCE((SELECT SUM(q.points) FROM monolith.question q WHERE q.assessment_id = a.assessment_id), 0),
        COALESCE(a.score, 0)
    );

UPDATE monolith.attempt a
SET score_percent = CASE
        WHEN a.max_score = 0 THEN 0
        ELSE ROUND((a.score::numeric * 100) / a.max_score, 2)
    END,
    passed = CASE
        WHEN a.max_score = 0 THEN FALSE
        ELSE ROUND((a.score::numeric * 100) / a.max_score, 2) >= COALESCE(ass.passing_score, 0)
    END
FROM monolith.assessment ass
WHERE ass.assessment_id = a.assessment_id;

ALTER TABLE monolith.attempt
    ALTER COLUMN attempt_number SET NOT NULL,
    ALTER COLUMN score SET DEFAULT 0,
    ALTER COLUMN score SET NOT NULL,
    ALTER COLUMN max_score SET NOT NULL,
    ALTER COLUMN score_percent SET NOT NULL,
    ALTER COLUMN passed SET NOT NULL,
    ADD CONSTRAINT ck_attempt_number CHECK (attempt_number > 0),
    ADD CONSTRAINT ck_attempt_score CHECK (score >= 0 AND score <= max_score),
    ADD CONSTRAINT ck_attempt_max_score CHECK (max_score >= 0),
    ADD CONSTRAINT uq_attempt_assessment_user_number
        UNIQUE (assessment_id, user_id, attempt_number),
    ADD CONSTRAINT fk_attempt_enrollment
        FOREIGN KEY (enrollment_id) REFERENCES monolith.enrollment (enrollment_id);

ALTER TABLE monolith.attempt_answer
    ADD COLUMN is_correct boolean NOT NULL DEFAULT FALSE,
    ADD COLUMN points_awarded bigint NOT NULL DEFAULT 0,
    ADD COLUMN created_at timestamptz NOT NULL DEFAULT now(),
    ADD CONSTRAINT ck_attempt_answer_points CHECK (points_awarded >= 0),
    ADD CONSTRAINT uq_attempt_answer_attempt_question UNIQUE (attempt_id, question_id);

UPDATE monolith.attempt_answer aa
SET is_correct = COALESCE(qo.is_correct, FALSE),
    points_awarded = CASE WHEN COALESCE(qo.is_correct, FALSE) THEN COALESCE(q.points, 0) ELSE 0 END
FROM monolith.question q, monolith.question_option qo
WHERE q.question_id = aa.question_id
  AND qo.option_id = aa.selected_option_id
  AND qo.question_id = q.question_id;

CREATE INDEX idx_enrollment_user_date
    ON monolith.enrollment (user_id, enrolled_at DESC, enrollment_id DESC);
CREATE INDEX idx_enrollment_course_date
    ON monolith.enrollment (course_id, enrolled_at DESC, enrollment_id DESC);
CREATE INDEX idx_assessment_course_status
    ON monolith.assessment (course_id, status, assessment_id);
CREATE INDEX idx_attempt_assessment_user
    ON monolith.attempt (assessment_id, user_id, attempt_number DESC);
