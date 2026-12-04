package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.enums.AssessmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Database access for quizzes. Spring Data writes the SQL from each method name, e.g.
 * findByIdAndActiveTrue -> "WHERE assessment_id = ? AND is_active = true".
 * Questions and options are saved through the Assessment (cascade), so they need no repository.
 */
public interface AssessmentRepository extends JpaRepository<Assessment, Long> {

    /** One quiz, ignoring soft-deleted ones. */
    Optional<Assessment> findByIdAndActiveTrue(Long id);

    /** All of a course's quizzes in any status (trainer/admin view). */
    List<Assessment> findByCourseIdAndActiveTrueOrderByIdAsc(Long courseId);

    /** A course's quizzes in one status - learners only get PUBLISHED. */
    List<Assessment> findByCourseIdAndStatusAndActiveTrueOrderByIdAsc(Long courseId, AssessmentStatus status);
}
