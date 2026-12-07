-- Test-only copies of the columns M5 reads from other modules' tables.
-- Add defaults for fields managed by JPA callbacks so fixtures also work when Hibernate creates the table.
CREATE TABLE IF NOT EXISTS monolith.course (
    course_id   BIGINT       NOT NULL PRIMARY KEY,
    trainer_id  BIGINT       NOT NULL,
    name        VARCHAR(155) NOT NULL,
    status      VARCHAR(30),
    is_active   BOOLEAN DEFAULT TRUE
);

-- M2's Course entity (on develop) lets Hibernate create monolith.course without is_active; V1 on PostgreSQL has it.
ALTER TABLE monolith.course ADD COLUMN IF NOT EXISTS is_active BOOLEAN DEFAULT TRUE;

CREATE TABLE IF NOT EXISTS monolith.enrollment (
    enrollment_id BIGINT NOT NULL PRIMARY KEY,
    user_id       BIGINT,
    course_id     BIGINT,
    status        VARCHAR(30),
    enrolled_at   TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    completed_at  TIMESTAMP WITH TIME ZONE,
    created_by    BIGINT,
    updated_at    TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE monolith.enrollment ADD COLUMN IF NOT EXISTS enrolled_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE monolith.enrollment ADD COLUMN IF NOT EXISTS completed_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE monolith.enrollment ADD COLUMN IF NOT EXISTS created_by BIGINT;
ALTER TABLE monolith.enrollment ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE monolith.enrollment ALTER COLUMN enrolled_at SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE monolith.enrollment ALTER COLUMN updated_at SET DEFAULT CURRENT_TIMESTAMP;

DELETE FROM monolith.enrollment;
DELETE FROM monolith.course;

-- Trainer 5 owns courses 1 and 2; trainer 6 owns course 3; course 4 is inactive.
INSERT INTO monolith.course (course_id, trainer_id, name, status, is_active) VALUES
    (1, 5, 'Java Fundamentals', 'AVAILABLE', TRUE),
    (2, 5, 'Spring Boot APIs', 'AVAILABLE', TRUE),
    (3, 6, 'React Basics', 'AVAILABLE', TRUE),
    (4, 5, 'Old Course', 'ARCHIVED', FALSE);

-- Learner 7: completed 1 and 3, active on 2. Learner 8: completed 1. Learner 9: cancelled 1.
INSERT INTO monolith.enrollment (enrollment_id, user_id, course_id, status, completed_at) VALUES
    (11, 7, 1, 'COMPLETED', TIMESTAMP WITH TIME ZONE '2026-11-20 10:00:00+00'),
    (12, 7, 2, 'ACTIVE',    NULL),
    (13, 7, 3, 'COMPLETED', TIMESTAMP WITH TIME ZONE '2026-11-25 10:00:00+00'),
    (21, 8, 1, 'COMPLETED', TIMESTAMP WITH TIME ZONE '2026-11-22 10:00:00+00'),
    (31, 9, 1, 'CANCELLED', NULL);
