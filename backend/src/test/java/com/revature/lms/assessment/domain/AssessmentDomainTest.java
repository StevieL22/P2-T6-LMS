package com.revature.lms.assessment.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssessmentDomainTest {

    @Test
    void assessmentInitializesItsStatusAndTimestamps() {
        Assessment assessment = new Assessment(7L, "Quiz", "Description", 70, 30, 2, 11L);
        assertEquals(7L, assessment.getCourseId());
        assertEquals("Quiz", assessment.getTitle());
        assertEquals("Description", assessment.getDescription());
        assertEquals(70L, assessment.getPassMarkPercent());
        assertEquals(30, assessment.getTimeLimitMinutes());
        assertEquals(2L, assessment.getMaxAttempts());
        assertEquals(AssessmentStatus.DRAFT, assessment.getStatus());

        assessment.prePersist();
        var createdAt = assessment.getCreatedAt();
        assertNotNull(createdAt);
        assertNotNull(assessment.getUpdatedAt());

        assessment.prePersist();
        assertEquals(createdAt, assessment.getCreatedAt());
        assessment.preUpdate();
        assertNotNull(assessment.getUpdatedAt());
    }

    @Test
    void questionInitializesItsFieldsAndTimestamps() {
        Question question = new Question(3L, "Prompt", QuestionType.TRUE_FALSE, 4, 2L, 11L);

        assertEquals(3L, question.getAssessmentId());
        assertEquals("Prompt", question.getText());
        assertEquals(QuestionType.TRUE_FALSE, question.getType());
        assertEquals(4L, question.getPoints());
        assertEquals(2L, question.getPosition());
        question.prePersist();
        assertNotNull(question.getCreatedAt());
        assertNotNull(question.getUpdatedAt());
        question.preUpdate();
        assertNotNull(question.getUpdatedAt());
    }

    @Test
    void questionOptionInitializesItsFieldsAndTimestamps() {
        QuestionOption option = new QuestionOption(31L, "Correct", true, 1L, 11L);

        assertEquals(31L, option.getQuestionId());
        assertEquals("Correct", option.getText());
        assertTrue(option.isCorrect());
        assertEquals(1L, option.getPosition());
        option.prePersist();
        assertNotNull(option.getCreatedAt());
        assertNotNull(option.getUpdatedAt());
        option.preUpdate();
        assertNotNull(option.getUpdatedAt());
    }

    @Test
    void attemptInitializesSubmissionStateAndTimestamp() {
        Attempt attempt = new Attempt(3L, 22L, 41L, 2, 3L, 4L,
                BigDecimal.valueOf(75), false);

        assertEquals(3L, attempt.getAssessmentId());
        assertEquals(22L, attempt.getUserId());
        assertEquals(41L, attempt.getEnrolmentId());
        assertEquals(2, attempt.getAttemptNumber());
        assertEquals(3L, attempt.getScore());
        assertEquals(4L, attempt.getMaxScore());
        assertEquals(BigDecimal.valueOf(75), attempt.getScorePercent());
        assertFalse(attempt.isPassed());
        assertEquals("SUBMITTED", attempt.getStatus());
        attempt.prePersist();
        assertNotNull(attempt.getSubmittedAt());
    }

    @Test
    void attemptAnswerInitializesItsFieldsAndTimestamp() {
        AttemptAnswer answer = new AttemptAnswer(51L, 31L, null, false, 0L);

        assertEquals(51L, answer.getAttemptId());
        assertEquals(31L, answer.getQuestionId());
        assertNull(answer.getSelectedOptionId());
        assertFalse(answer.isCorrect());
        assertEquals(0L, answer.getPointsAwarded());
        answer.prePersist();
        assertNotNull(answer.getCreatedAt());
    }
}
