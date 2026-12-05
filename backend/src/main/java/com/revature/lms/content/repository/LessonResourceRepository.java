package com.revature.lms.content.repository;

import java.util.List;
import java.util.Optional;

import com.revature.lms.content.domain.LessonResource;

import org.springframework.data.jpa.repository.JpaRepository;

// Spring Data JPA derives the queries from the method names.
public interface LessonResourceRepository extends JpaRepository<LessonResource, Long> {

    Optional<LessonResource> findByIdAndLessonId(Long id, Long lessonId);

    List<LessonResource> findByLessonIdOrderByPositionAsc(Long lessonId);
}
