package com.revature.lms.content.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.revature.lms.content.domain.Lesson;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

// Spring Data JPA derives the queries from the method names.
public interface LessonRepository extends JpaRepository<Lesson, Long> {

    Optional<Lesson> findByIdAndModuleId(Long id, Long moduleId);

    List<Lesson> findByModuleIdAndActiveTrueOrderByPositionAsc(Long moduleId);

    // Include inactive rows when deciding which positions are available.
    List<Lesson> findByModuleIdOrderByPositionAsc(Long moduleId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Lesson> findForUpdateByModuleIdOrderByIdAsc(Long moduleId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Lesson> findForUpdateByIdAndModuleId(Long id, Long moduleId);

    // Pass the IDs of active modules in the course when calculating completion.
    List<Lesson> findByModuleIdInAndActiveTrueAndRequiredTrue(Collection<Long> moduleIds);
}
