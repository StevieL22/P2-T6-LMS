-- M5 Reviews demo data. Works on PostgreSQL (after all Flyway migrations) and on the H2 demo backend.
-- Safe to run again: it first removes only its own rows (user ids 9001-9099, course ids 9101-9199,
-- enrolment ids 9201-9299). Every demo login uses the password  ReviewDemo2026!
-- (BCrypt strength 12, the same encoder as M1's PasswordConfiguration).
--
-- PostgreSQL:  "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d lms -f DOCS/m5-demo/m5-demo-seed.sql

DELETE FROM monolith.notification WHERE recipient_id BETWEEN 9001 AND 9099;
DELETE FROM monolith.admin_audit WHERE admin_id BETWEEN 9001 AND 9099;
DELETE FROM monolith.review WHERE enrollment_id BETWEEN 9201 AND 9299 OR user_id BETWEEN 9001 AND 9099;
DELETE FROM monolith.enrollment WHERE enrollment_id BETWEEN 9201 AND 9299;
DELETE FROM monolith.course WHERE course_id BETWEEN 9101 AND 9199;
DELETE FROM monolith.user_role WHERE user_id BETWEEN 9001 AND 9099;
DELETE FROM monolith."user" WHERE user_id BETWEEN 9001 AND 9099;

-- Users (M1 tables). Display names in reviews become "First L."
INSERT INTO monolith."user" (user_id, email, password_hash, first_name, last_name, phone, is_active,
                             failed_login_attempts, created_at, updated_at) VALUES
    (9001, 'ada.admin@m5.demo',    '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Ada',  'Admin',   NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9002, 'tara.trainer@m5.demo', '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Tara', 'Trainer', NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9003, 'omar.trainer@m5.demo', '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Omar', 'Okafor',  NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9004, 'leo.learner@m5.demo',  '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Leo',  'Learner', NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9005, 'mia.learner@m5.demo',  '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Mia',  'Moreno',  NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9006, 'noah.learner@m5.demo', '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Noah', 'Nguyen',  NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO monolith.user_role (user_id, role_id)
SELECT u.user_id, r.role_id
FROM monolith."user" u
JOIN monolith.app_role r ON r.name = CASE
        WHEN u.user_id = 9001 THEN 'ADMIN'
        WHEN u.user_id IN (9002, 9003) THEN 'TRAINER'
        ELSE 'LEARNER' END
WHERE u.user_id BETWEEN 9001 AND 9006;

-- Courses (M2's table; status uses M2's CourseStatus values): Tara owns Java + Spring, Omar owns React.
INSERT INTO monolith.course (course_id, trainer_id, name, status, is_active) VALUES
    (9101, 9002, 'Java Fundamentals', 'AVAILABLE', TRUE),
    (9102, 9002, 'Spring Boot APIs',  'AVAILABLE', TRUE),
    (9103, 9003, 'React Basics',      'AVAILABLE', TRUE);

-- Enrolments (M4's table). Leo: Java + React COMPLETED (can review), Spring ACTIVE (greyed out / 403).
INSERT INTO monolith.enrollment (enrollment_id, user_id, course_id, status, enrolled_at, completed_at) VALUES
    (9201, 9004, 9101, 'COMPLETED', TIMESTAMP '2026-10-01 09:00:00', TIMESTAMP '2026-11-20 16:00:00'),
    (9202, 9004, 9102, 'ACTIVE',    TIMESTAMP '2026-11-01 09:00:00', NULL),
    (9203, 9004, 9103, 'COMPLETED', TIMESTAMP '2026-10-05 09:00:00', TIMESTAMP '2026-11-28 16:00:00'),
    (9204, 9005, 9101, 'COMPLETED', TIMESTAMP '2026-10-01 09:00:00', TIMESTAMP '2026-11-02 16:00:00'),
    (9205, 9005, 9103, 'COMPLETED', TIMESTAMP '2026-10-01 09:00:00', TIMESTAMP '2026-11-10 16:00:00'),
    (9206, 9006, 9101, 'COMPLETED', TIMESTAMP '2026-10-01 09:00:00', TIMESTAMP '2026-11-05 16:00:00'),
    (9207, 9006, 9102, 'COMPLETED', TIMESTAMP '2026-10-01 09:00:00', TIMESTAMP '2026-11-12 16:00:00');

-- Reviews: one already public (Java 5 stars), three waiting in the admin queue (one is spam to reject).
INSERT INTO monolith.review (enrollment_id, course_id, user_id, rating, comment, status, is_active,
                             moderated_by, moderated_at, created_at, updated_at) VALUES
    (9204, 9101, 9005, 5, 'Clear explanations and the labs were really useful.', 'APPROVED', TRUE,
        9001, TIMESTAMP '2026-11-03 10:00:00', TIMESTAMP '2026-11-03 09:00:00', TIMESTAMP '2026-11-03 09:00:00'),
    (9206, 9101, 9006, 3, 'Solid content, but some of the videos are far too long.', 'PENDING', TRUE,
        NULL, NULL, TIMESTAMP '2026-11-06 09:00:00', TIMESTAMP '2026-11-06 09:00:00'),
    (9205, 9103, 9005, 4, 'Hooks finally make sense, great small examples.', 'PENDING', TRUE,
        NULL, NULL, TIMESTAMP '2026-11-11 09:00:00', TIMESTAMP '2026-11-11 09:00:00'),
    (9207, 9102, 9006, 1, 'Buy my course instead at cheap-courses dot example!!!', 'PENDING', TRUE,
        NULL, NULL, TIMESTAMP '2026-11-13 09:00:00', TIMESTAMP '2026-11-13 09:00:00');
