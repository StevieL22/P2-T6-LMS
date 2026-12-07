-- Demo data for M6 reports
-- Your own accounts get bells
-- Safe to run again
-- Run after the M5 seed
-- Clear M6 quizzes before M5
-- Load it using psql
-- Demo password is ReviewDemo2026!

-- Clear only M6 demo rows
DELETE FROM monolith.attempt WHERE attempt_id BETWEEN 9601 AND 9699;
DELETE FROM monolith.assessment WHERE assessment_id BETWEEN 9501 AND 9599;
DELETE FROM monolith.notification WHERE notification_id BETWEEN 9701 AND 9799
    OR notification_id BETWEEN 97000000 AND 97999999;
DELETE FROM monolith.admin_audit WHERE audit_id BETWEEN 9801 AND 9899;
DELETE FROM monolith.course WHERE course_id = 9104;

-- Same people as M5 seed
INSERT INTO monolith."user" (user_id, email, password_hash, first_name, last_name, phone, is_active,
                             failed_login_attempts, created_at, updated_at) VALUES
    (9001, 'ada.admin@m5.demo',    '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Ada',  'Admin',   NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9002, 'tara.trainer@m5.demo', '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Tara', 'Trainer', NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9003, 'omar.trainer@m5.demo', '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Omar', 'Okafor',  NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9004, 'leo.learner@m5.demo',  '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Leo',  'Learner', NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9005, 'mia.learner@m5.demo',  '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Mia',  'Moreno',  NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9006, 'noah.learner@m5.demo', '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Noah', 'Nguyen',  NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9007, 'pia.learner@m5.demo',  '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Pia',  'Patel',   NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9008, 'raj.learner@m5.demo',  '$2a$12$8Eiy7MseH3YAlGDF6De2q.GlsNAQzZxCYRgIxzo0qGEoKHAQ0tgPe', 'Raj',  'Rao',     NULL, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (user_id) DO NOTHING;

INSERT INTO monolith.user_role (user_id, role_id)
SELECT u.user_id, r.role_id
FROM monolith."user" u
JOIN monolith.app_role r ON r.name = CASE
        WHEN u.user_id = 9001 THEN 'ADMIN'
        WHEN u.user_id IN (9002, 9003) THEN 'TRAINER'
        ELSE 'LEARNER' END
WHERE u.user_id BETWEEN 9001 AND 9008
  AND NOT EXISTS (SELECT 1 FROM monolith.user_role x WHERE x.user_id = u.user_id);

-- M5 courses plus M4 draft
INSERT INTO monolith.course (course_id, trainer_id, name, status, is_active) VALUES
    (9101, 9002, 'Java Fundamentals', 'AVAILABLE', TRUE),
    (9102, 9002, 'Spring Boot APIs',  'AVAILABLE', TRUE),
    (9103, 9003, 'React Basics',      'AVAILABLE', TRUE),
    (9104, 9003, 'React Advanced',    'DRAFT',     TRUE)
ON CONFLICT (course_id) DO NOTHING;

-- Same enrolments as M5 seed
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
    (9210, 9008, 9103, 'ACTIVE',    TIMESTAMP '2026-10-01 09:00:00', NULL)
ON CONFLICT (enrollment_id) DO NOTHING;

-- Quizzes named like M4
INSERT INTO monolith.assessment (assessment_id, course_id, title, passing_score, max_attempts) VALUES
    (9501, 9101, 'Module 1 Quiz',         70, 3),
    (9502, 9101, 'Module 2 Quiz',         60, 3),
    (9503, 9102, 'Spring Boot APIs Quiz', 70, 3),
    (9504, 9103, 'React Basics Quiz',     60, 3);

-- Three learners end at risk
-- Scores out of 100
INSERT INTO monolith.attempt (attempt_id, assessment_id, user_id, enrollment_id, attempt_number, score, max_score,
                              score_percent, passed, status, submitted_at)
SELECT v.id, v.quiz, v.learner, e.enrollment_id, ROW_NUMBER() OVER (PARTITION BY v.quiz, v.learner ORDER BY v.at),
       v.score, 100, v.score, v.score >= s.passing_score, 'SUBMITTED', v.at
FROM (VALUES
    (9601, 9501, 9004, 85, TIMESTAMP '2026-10-20 10:00:00'),
    (9602, 9502, 9004, 72, TIMESTAMP '2026-11-10 10:00:00'),
    (9603, 9504, 9004, 80, TIMESTAMP '2026-11-20 10:00:00'),
    (9604, 9503, 9004, 55, TIMESTAMP '2026-12-03 10:00:00'),
    (9605, 9501, 9005, 92, TIMESTAMP '2026-10-15 10:00:00'),
    (9606, 9502, 9005, 88, TIMESTAMP '2026-10-25 10:00:00'),
    (9607, 9504, 9005, 90, TIMESTAMP '2026-11-05 10:00:00'),
    (9608, 9501, 9006, 78, TIMESTAMP '2026-10-18 10:00:00'),
    (9609, 9503, 9006, 82, TIMESTAMP '2026-11-08 10:00:00'),
    (9610, 9501, 9007, 30, TIMESTAMP '2026-11-25 10:00:00'),
    (9611, 9501, 9007, 45, TIMESTAMP '2026-12-02 10:00:00'),
    (9612, 9501, 9008, 74, TIMESTAMP '2026-10-22 10:00:00'),
    (9613, 9504, 9008, 50, TIMESTAMP '2026-11-18 10:00:00'),
    (9614, 9504, 9008, 52, TIMESTAMP '2026-11-26 10:00:00'),
    (9615, 9504, 9008, 58, TIMESTAMP '2026-12-04 10:00:00')
) AS v(id, quiz, learner, score, at)
JOIN monolith.assessment s ON s.assessment_id = v.quiz
LEFT JOIN monolith.enrollment e ON e.user_id = v.learner AND e.course_id = s.course_id;

-- Starter bells for every admin
INSERT INTO monolith.notification (notification_id, recipient_id, notification_type, priority, title, message,
                                   is_read, read_at, created_at)
SELECT 97000000 + u.user_id * 10 + n.k, u.user_id, n.type, n.priority, n.title, n.message, n.is_read,
       CASE WHEN n.is_read THEN CURRENT_TIMESTAMP - INTERVAL '1 day' END, CURRENT_TIMESTAMP - n.age
FROM monolith."user" u
JOIN monolith.user_role ur ON ur.user_id = u.user_id
JOIN monolith.app_role r ON r.role_id = ur.role_id AND r.name = 'ADMIN'
CROSS JOIN (VALUES
    (1, 'SYSTEM', 'HIGH', 'Reviews waiting', '3 course reviews need moderation and one looks like spam.', FALSE, INTERVAL '30 minutes'),
    (2, 'SYSTEM', 'MEDIUM', 'Learners at risk', '3 learners failed their latest quiz. Pia Patel has 1 attempt left.', FALSE, INTERVAL '2 hours'),
    (3, 'COURSE_PUBLISHED', 'LOW', 'New course available', 'React Basics has just been published.', FALSE, INTERVAL '5 hours'),
    (4, 'SYSTEM', 'LOW', 'Draft course', 'Omar Okafor saved React Advanced as a draft.', TRUE, INTERVAL '26 hours')
) AS n(k, type, priority, title, message, is_read, age)
WHERE u.is_active;

-- Weakest learner per trainer
INSERT INTO monolith.notification (notification_id, recipient_id, notification_type, priority, title, message,
                                   is_read, read_at, created_at)
SELECT DISTINCT ON (c.trainer_id) 97000000 + c.trainer_id * 10 + 5, c.trainer_id, 'SYSTEM', 'HIGH', 'Learner needs help',
       l.first_name || ' ' || l.last_name || ' scored ' || ROUND(a.score_percent) || '% on ' || s.title || ' with '
           || CASE s.max_attempts - x.used WHEN 0 THEN 'no attempts left.' WHEN 1 THEN '1 attempt left.'
              ELSE (s.max_attempts - x.used) || ' attempts left.' END,
       FALSE, NULL, CURRENT_TIMESTAMP - INTERVAL '1 hour'
FROM monolith.attempt a
JOIN monolith.assessment s ON s.assessment_id = a.assessment_id
JOIN monolith.course c ON c.course_id = s.course_id
JOIN monolith."user" l ON l.user_id = a.user_id
CROSS JOIN LATERAL (SELECT COUNT(*) AS used FROM monolith.attempt y
                    WHERE y.user_id = a.user_id AND y.assessment_id = a.assessment_id) x
WHERE a.attempt_id BETWEEN 9601 AND 9699 AND a.passed = false
AND a.attempt_id = (SELECT MAX(z.attempt_id) FROM monolith.attempt z
                    WHERE z.user_id = a.user_id AND z.assessment_id = a.assessment_id)
ORDER BY c.trainer_id, a.score_percent;

-- Busiest course per trainer
INSERT INTO monolith.notification (notification_id, recipient_id, notification_type, priority, title, message,
                                   is_read, read_at, created_at)
SELECT DISTINCT ON (c.trainer_id) 97000000 + c.trainer_id * 10 + 6, c.trainer_id, 'SYSTEM', 'MEDIUM', 'Quiz results ready',
       COUNT(a.attempt_id) || ' quiz attempts are in for ' || c.name || '.', FALSE, NULL, CURRENT_TIMESTAMP - INTERVAL '4 hours'
FROM monolith.course c
JOIN monolith.assessment s ON s.course_id = c.course_id
JOIN monolith.attempt a ON a.assessment_id = s.assessment_id AND a.attempt_id BETWEEN 9601 AND 9699
GROUP BY c.trainer_id, c.course_id, c.name
ORDER BY c.trainer_id, COUNT(a.attempt_id) DESC;

-- Starter bell for every trainer
INSERT INTO monolith.notification (notification_id, recipient_id, notification_type, priority, title, message,
                                   is_read, read_at, created_at)
SELECT 97000000 + u.user_id * 10 + 7, u.user_id, 'COURSE_PUBLISHED', 'LOW', 'New course available',
       'React Basics has just been published.', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP - INTERVAL '30 hours'
FROM monolith."user" u
JOIN monolith.user_role ur ON ur.user_id = u.user_id
JOIN monolith.app_role r ON r.role_id = ur.role_id AND r.name = 'TRAINER'
WHERE u.is_active;

-- Welcome for learners not enrolled
INSERT INTO monolith.notification (notification_id, recipient_id, notification_type, priority, title, message,
                                   is_read, read_at, created_at)
SELECT 97000000 + u.user_id * 10 + 8, u.user_id, 'SYSTEM', 'MEDIUM', 'Welcome to Team 6 LMS',
       'Open Courses to enrol and start your first lesson.', FALSE, NULL, CURRENT_TIMESTAMP - INTERVAL '6 hours'
FROM monolith."user" u
JOIN monolith.user_role ur ON ur.user_id = u.user_id
JOIN monolith.app_role r ON r.role_id = ur.role_id AND r.name = 'LEARNER'
WHERE u.is_active AND NOT EXISTS (SELECT 1 FROM monolith.enrollment e WHERE e.user_id = u.user_id);

-- Learner bells from their results
INSERT INTO monolith.notification (notification_id, recipient_id, notification_type, priority, title, message,
                                   is_read, read_at, created_at) VALUES
    (9706, 9004, 'ATTEMPT_GRADED', 'MEDIUM', 'Quiz not passed', 'You scored 55% on Spring Boot APIs Quiz. 2 attempts left.', FALSE, NULL, CURRENT_TIMESTAMP - INTERVAL '3 hours'),
    (9707, 9004, 'COURSE_COMPLETED', 'MEDIUM', 'Course completed', 'Congratulations! You completed React Basics.', FALSE, NULL, CURRENT_TIMESTAMP - INTERVAL '8 hours'),
    (9708, 9004, 'ATTEMPT_GRADED', 'MEDIUM', 'Quiz passed', 'You passed React Basics Quiz with 80%.', TRUE, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP - INTERVAL '2 days'),
    (9709, 9007, 'ATTEMPT_GRADED', 'HIGH', 'Quiz not passed', 'You scored 45% on Module 1 Quiz. 1 attempt left.', FALSE, NULL, CURRENT_TIMESTAMP - INTERVAL '4 hours'),
    (9710, 9008, 'ATTEMPT_GRADED', 'HIGH', 'Quiz not passed', 'You scored 58% on React Basics Quiz. No attempts left. Please contact your trainer.', FALSE, NULL, CURRENT_TIMESTAMP - INTERVAL '5 hours'),
    (9711, 9008, 'SYSTEM', 'HIGH', 'Your quiz needs attention', 'You scored 58% on React Basics Quiz. No attempts left. Please contact your trainer.', FALSE, NULL, CURRENT_TIMESTAMP - INTERVAL '1 day');

-- Earlier admin actions
INSERT INTO monolith.admin_audit (audit_id, created_at, admin_id, action, detail) VALUES
    (9801, CURRENT_TIMESTAMP - INTERVAL '3 days', 9001, 'BROADCAST', 'MEDIUM priority to 5 users: Welcome to Sprint 2'),
    (9802, CURRENT_TIMESTAMP - INTERVAL '1 day', 9001, 'NOTIFY', 'HIGH priority to Raj Rao: Your quiz needs attention');
