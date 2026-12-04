package com.revature.lms.content.repository;

import java.util.List;
import java.util.Optional;

import com.revature.lms.content.domain.LessonProgress;

import org.springframework.data.jpa.repository.JpaRepository;

// Spring Data JPA derives the queries from the method names.
public interface LessonProgressRepository extends JpaRepository<LessonProgress, Long> {

    // Use the same enrollment and lesson pair as the database's unique constraint.
    Optional<LessonProgress> findByEnrollmentIdAndLessonId(Long enrollmentId, Long lessonId);

    List<LessonProgress> findByEnrollmentId(Long enrollmentId);
}
