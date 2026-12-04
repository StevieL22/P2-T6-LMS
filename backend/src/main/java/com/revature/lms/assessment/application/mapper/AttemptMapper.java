package com.revature.lms.assessment.application.mapper;

import com.revature.lms.assessment.application.dto.AttemptResultResponse;
import com.revature.lms.assessment.application.dto.AttemptResultResponse.AnswerResult;
import com.revature.lms.assessment.domain.entity.Attempt;
import org.springframework.stereotype.Component;

/** Attempt entity -> API response (a CODING answer includes the learner's own code and tests passed). */
@Component
public class AttemptMapper {

    public AttemptResultResponse toResult(Attempt attempt) {
        return new AttemptResultResponse(
                attempt.getId(),
                attempt.getAssessment().getId(),
                attempt.getUserId(),
                attempt.getAttemptNumber(),
                attempt.getStatus(),
                attempt.getStartedAt(),
                attempt.getDeadlineAt(),
                attempt.getSubmittedAt(),
                attempt.getScore(),
                attempt.getEarnedPoints(),
                attempt.getTotalPoints(),
                attempt.getAssessment().getPassingScore(),
                attempt.getPassed(),
                attempt.getAnswers().stream()
                        .map(answer -> new AnswerResult(answer.getQuestionId(), answer.getSelectedOptionId(),
                                answer.isCorrect(), answer.getPointsAwarded(), answer.getCodeAnswer(),
                                answer.getTestsPassed(), answer.getTestsTotal()))
                        .toList());
    }
}
