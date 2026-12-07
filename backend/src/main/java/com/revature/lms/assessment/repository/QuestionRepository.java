package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.domain.Question;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    List<Question> findByAssessmentIdOrderByPositionAsc(Long assessmentId);
}
