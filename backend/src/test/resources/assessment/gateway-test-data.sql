-- Minimal copies of the two V1 tables the assessment gateways read (only the columns they use).
-- Runs before every test in AssessmentJdbcGatewaysTest on the in-memory H2 database.
CREATE SCHEMA IF NOT EXISTS monolith;

CREATE TABLE IF NOT EXISTS monolith.course (
    course_id  bigint PRIMARY KEY,
    trainer_id bigint NOT NULL,
    name       varchar(155) NOT NULL,
    is_active  boolean NOT NULL DEFAULT true
);

CREATE TABLE IF NOT EXISTS monolith.enrollment (
    enrollment_id bigint PRIMARY KEY,
    user_id       bigint NOT NULL,
    course_id     bigint NOT NULL,
    status        varchar NOT NULL
);

DELETE FROM monolith.enrollment;
DELETE FROM monolith.course;

INSERT INTO monolith.course (course_id, trainer_id, name, is_active) VALUES
    (100, 5, 'Java Fundamentals', true),
    (200, 6, 'Old Course', false);

INSERT INTO monolith.enrollment (enrollment_id, user_id, course_id, status) VALUES
    (1, 7, 100, 'ACTIVE'),
    (2, 8, 100, 'COMPLETED'),
    (3, 9, 100, 'CANCELLED');
