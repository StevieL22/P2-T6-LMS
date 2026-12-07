CREATE TABLE monolith.course_prerequisite (
    course_id BIGINT NOT NULL,
    prerequisite_course_id BIGINT NOT NULL,
    CONSTRAINT pk_course_prerequisite PRIMARY KEY (course_id, prerequisite_course_id),
    CONSTRAINT fk_course_prerequisite_course
        FOREIGN KEY (course_id) REFERENCES monolith.course (course_id),
    CONSTRAINT fk_course_prerequisite_prerequisite
        FOREIGN KEY (prerequisite_course_id) REFERENCES monolith.course (course_id)
);
