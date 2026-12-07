package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.domain.QuestionOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionOptionRepository extends JpaRepository<QuestionOption, Long> {

    List<QuestionOption> findByQuestionIdOrderByPositionAsc(Long questionId);
}
