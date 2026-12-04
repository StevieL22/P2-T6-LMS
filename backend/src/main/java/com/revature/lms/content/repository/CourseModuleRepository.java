package com.revature.lms.content.repository;

import java.util.List;
import java.util.Optional;

import com.revature.lms.content.domain.CourseModule;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

// Spring Data JPA derives the queries from the method names.
public interface CourseModuleRepository extends JpaRepository<CourseModule, Long> {

    Optional<CourseModule> findByIdAndCourseId(Long id, Long courseId);

    List<CourseModule> findByCourseIdAndActiveTrueOrderByPositionAsc(Long courseId);

    // Inactive modules still occupy positions in the database's unique constraint.
    List<CourseModule> findByCourseIdOrderByPositionAsc(Long courseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CourseModule> findForUpdateByIdAndCourseId(Long id, Long courseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<CourseModule> findForUpdateByCourseIdOrderByIdAsc(Long courseId);
}
