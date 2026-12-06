-- Only for the in-memory H2 demo backend (m5-demo-h2.ps1): Hibernate creates the tables that have
-- entities (user, app_role, user_role, review, notification, admin_audit); this adds the two tables
-- M5 reads without entities (course, enrollment) and the three roles V2 inserts on PostgreSQL.
CREATE TABLE IF NOT EXISTS monolith.course (
    course_id  BIGINT       NOT NULL PRIMARY KEY,
    trainer_id BIGINT       NOT NULL,
    name       VARCHAR(155) NOT NULL,
    status     VARCHAR(30),
    is_active  BOOLEAN DEFAULT TRUE
);
-- M2's Course entity (on develop) lets Hibernate create monolith.course without is_active; V1 on PostgreSQL has it.
ALTER TABLE monolith.course ADD COLUMN IF NOT EXISTS is_active BOOLEAN DEFAULT TRUE;

CREATE TABLE IF NOT EXISTS monolith.enrollment (
    enrollment_id BIGINT NOT NULL PRIMARY KEY,
    user_id       BIGINT,
    course_id     BIGINT,
    status        VARCHAR(30),
    enrolled_at   TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    completed_at  TIMESTAMP WITH TIME ZONE
);
INSERT INTO monolith.app_role (name) VALUES ('ADMIN'), ('TRAINER'), ('LEARNER');
