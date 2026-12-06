-- M5 Reviews demo data. Works on PostgreSQL (after all Flyway migrations) and on the H2 demo backend.
-- Safe to run again: it first removes only its own rows (user ids 9001-9099, course ids 9101-9199,
-- enrolment ids 9201-9299, trainer feedback request/answer ids 9300-9399). Every demo login uses the password  ReviewDemo2026!
-- (BCrypt strength 12, the same encoder as M1's PasswordConfiguration).
--
-- PostgreSQL:  "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -d lms -f DOCS/m5-demo/m5-demo-seed.sql

DELETE FROM monolith.trainer_feedback_response WHERE response_id BETWEEN 9300 AND 9399
    OR request_id BETWEEN 9300 AND 9399 OR learner_id BETWEEN 9001 AND 9099;
DELETE FROM monolith.trainer_feedback_request WHERE request_id BETWEEN 9300 AND 9399 OR course_id BETWEEN 9101 AND 9199;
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
    (9006, 'noah.learner@m5.demo', '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Noah', 'Nguyen',  NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9007, 'pia.learner@m5.demo',  '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Pia',  'Patel',   NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9008, 'raj.learner@m5.demo',  '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Raj',  'Rao',     NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO monolith.user_role (user_id, role_id)
SELECT u.user_id, r.role_id
FROM monolith."user" u
JOIN monolith.app_role r ON r.name = CASE
        WHEN u.user_id = 9001 THEN 'ADMIN'
        WHEN u.user_id IN (9002, 9003) THEN 'TRAINER'
        ELSE 'LEARNER' END
WHERE u.user_id BETWEEN 9001 AND 9008;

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
    (9207, 9006, 9102, 'COMPLETED', TIMESTAMP '2026-10-01 09:00:00', TIMESTAMP '2026-11-12 16:00:00'),
    (9208, 9007, 9101, 'ACTIVE',    TIMESTAMP '2026-10-01 09:00:00', NULL),
    (9209, 9008, 9101, 'COMPLETED', TIMESTAMP '2026-10-01 09:00:00', TIMESTAMP '2026-11-15 16:00:00'),
    (9210, 9008, 9103, 'ACTIVE',    TIMESTAMP '2026-10-01 09:00:00', NULL);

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

-- Private trainer feedback (ids 9300-9399). Results are anonymous for trainers (3+ answers needed).
--  9301 Tara / Java   CLOSED, 4 answers (Mia, Noah, Pia, Raj): overall 4.25 -> shown 4.3
--  9302 Tara / Java   OPEN, no answers yet -> Leo sees it under "Feedback requests" and can answer
--  9303 Omar / React  CLOSED, 3 answers (Leo, Mia, Raj): overall 2.67 -> shown 2.7 -> admin "Needs attention"
INSERT INTO monolith.trainer_feedback_request (request_id, course_id, trainer_id, status, message, opens_at, closes_at,
                                               closed_at, created_at, updated_at) VALUES
    (9301, 9101, 9002, 'CLOSED', 'How was the first half of Java Fundamentals?', TIMESTAMP '2026-11-01 09:00:00',
        TIMESTAMP '2026-11-15 17:00:00', TIMESTAMP '2026-11-15 17:00:00', TIMESTAMP '2026-11-01 09:00:00', TIMESTAMP '2026-11-15 17:00:00'),
    (9302, 9101, 9002, 'OPEN', 'Second half: tell me what to improve.', TIMESTAMP '2026-12-01 09:00:00',
        NULL, NULL, TIMESTAMP '2026-12-01 09:00:00', TIMESTAMP '2026-12-01 09:00:00'),
    (9303, 9103, 9003, 'CLOSED', NULL, TIMESTAMP '2026-11-10 09:00:00',
        NULL, TIMESTAMP '2026-11-24 17:00:00', TIMESTAMP '2026-11-10 09:00:00', TIMESTAMP '2026-11-24 17:00:00');

INSERT INTO monolith.trainer_feedback_response (response_id, request_id, learner_id, overall_rating, clarity_rating,
                                                pace_rating, helpfulness_rating, engagement_rating, comment, created_at) VALUES
    (9351, 9301, 9005, 5, 5, 4, 5, 5, 'Very clear explanations and great live coding.', TIMESTAMP '2026-11-03 18:00:00'),
    (9352, 9301, 9006, 4, 4, 3, 4, 4, 'Good, but the pace on generics was a bit fast.', TIMESTAMP '2026-11-05 18:00:00'),
    (9353, 9301, 9007, 4, 4, 4, 5, 3, NULL, TIMESTAMP '2026-11-08 18:00:00'),
    (9354, 9301, 9008, 4, 5, 4, 4, 4, 'Always answers questions patiently.', TIMESTAMP '2026-11-12 18:00:00'),
    (9361, 9303, 9004, 3, 2, 2, 3, 3, 'Hard to follow when the examples skip steps.', TIMESTAMP '2026-11-12 18:00:00'),
    (9362, 9303, 9005, 2, 2, 1, 3, 2, 'Too fast, and questions in chat were ignored.', TIMESTAMP '2026-11-14 18:00:00'),
    (9363, 9303, 9008, 3, 3, 2, 3, 3, NULL, TIMESTAMP '2026-11-20 18:00:00');
