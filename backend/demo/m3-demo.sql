\set ON_ERROR_STOP on
BEGIN;

-- Apply only to the dedicated local database after Flyway has run.
DO $$
BEGIN
    IF current_database() <> 'lms_m3_demo' THEN
        RAISE EXCEPTION 'Use the isolated lms_m3_demo database for M3 demo fixtures';
    END IF;
END
$$;

INSERT INTO monolith."user" (email, password_hash, first_name, last_name)
VALUES ('m3-trainer@example.test', 'DEMO_AUTH_ONLY', 'Demo', 'Trainer'),
       ('m3-learner@example.test', 'DEMO_AUTH_ONLY', 'Demo', 'Learner')
ON CONFLICT (email) DO NOTHING;

INSERT INTO monolith.course (trainer_id, name, status)
SELECT trainer.user_id, '[M3 DEMO] Web Accessibility Basics', 'AVAILABLE'
FROM monolith."user" trainer
WHERE trainer.email = 'm3-trainer@example.test'
  AND NOT EXISTS (
      SELECT 1 FROM monolith.course c
      WHERE c.trainer_id = trainer.user_id AND c.name = '[M3 DEMO] Web Accessibility Basics'
  );

UPDATE monolith.course
SET status = 'AVAILABLE'
WHERE name = '[M3 DEMO] Web Accessibility Basics'
  AND status = 'PUBLISHED';

INSERT INTO monolith.enrollment (user_id, course_id, status)
SELECT learner.user_id, c.course_id, 'ACTIVE'
FROM monolith."user" learner
JOIN monolith.course c ON c.name = '[M3 DEMO] Web Accessibility Basics'
JOIN monolith."user" trainer ON trainer.user_id = c.trainer_id AND trainer.email = 'm3-trainer@example.test'
WHERE learner.email = 'm3-learner@example.test'
ON CONFLICT (user_id, course_id) DO NOTHING;

INSERT INTO monolith.course_module (course_id, title, description, "position")
SELECT c.course_id, 'Getting started', 'Learn why accessible pages matter.', 1
FROM monolith.course c
JOIN monolith."user" trainer ON trainer.user_id = c.trainer_id AND trainer.email = 'm3-trainer@example.test'
WHERE c.name = '[M3 DEMO] Web Accessibility Basics'
  AND NOT EXISTS (SELECT 1 FROM monolith.course_module m WHERE m.course_id = c.course_id AND m."position" = 1);

INSERT INTO monolith.lesson (module_id, title, content, lesson_type, "position", is_required)
SELECT m.module_id, fixture.title, fixture.body, 'TEXT', fixture.position, fixture.required
FROM monolith.course_module m
JOIN monolith.course c ON c.course_id = m.course_id
JOIN monolith."user" trainer ON trainer.user_id = c.trainer_id AND trainer.email = 'm3-trainer@example.test'
CROSS JOIN (VALUES
    ('What is accessibility?', 'Accessible pages work for people with different abilities and input devices.', 1, true),
    ('Try keyboard navigation', 'Use Tab to navigate a page. Can you see which element has focus?', 2, false)
) AS fixture(title, body, position, required)
WHERE c.name = '[M3 DEMO] Web Accessibility Basics' AND m."position" = 1 AND m.title = 'Getting started'
  AND NOT EXISTS (
      SELECT 1 FROM monolith.lesson l WHERE l.module_id = m.module_id AND l."position" = fixture.position
  );

INSERT INTO monolith.lesson_resource (lesson_id, title, resource_type, resource_url, "position")
SELECT l.lesson_id, 'W3C accessibility introduction', 'LINK', 'https://www.w3.org/WAI/fundamentals/accessibility-intro/', 1
FROM monolith.lesson l
JOIN monolith.course_module m ON m.module_id = l.module_id
JOIN monolith.course c ON c.course_id = m.course_id
JOIN monolith."user" trainer ON trainer.user_id = c.trainer_id AND trainer.email = 'm3-trainer@example.test'
WHERE c.name = '[M3 DEMO] Web Accessibility Basics' AND m.title = 'Getting started'
  AND l.title = 'What is accessibility?'
  AND NOT EXISTS (SELECT 1 FROM monolith.lesson_resource r WHERE r.lesson_id = l.lesson_id AND r."position" = 1);

SELECT c.course_id AS demo_course_id
FROM monolith.course c
JOIN monolith."user" trainer ON trainer.user_id = c.trainer_id AND trainer.email = 'm3-trainer@example.test'
WHERE c.name = '[M3 DEMO] Web Accessibility Basics';

COMMIT;
