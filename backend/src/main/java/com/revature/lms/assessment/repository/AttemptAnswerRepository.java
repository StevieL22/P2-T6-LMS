package com.revature.lms.assessment.repository;

import com.revature.lms.assessment.domain.AttemptAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AttemptAnswerRepository extends JpaRepository<AttemptAnswer, Long> {

    List<AttemptAnswer> findByAttemptIdOrderByIdAsc(Long attemptId);
}
