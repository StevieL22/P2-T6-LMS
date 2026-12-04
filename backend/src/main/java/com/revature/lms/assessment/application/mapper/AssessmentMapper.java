package com.revature.lms.assessment.application.mapper;

import com.revature.lms.assessment.application.dto.AssessmentResponse;
import com.revature.lms.assessment.application.dto.AssessmentResponse.OptionView;
import com.revature.lms.assessment.application.dto.AssessmentResponse.QuestionView;
import com.revature.lms.assessment.application.dto.AssessmentSummaryResponse;
import com.revature.lms.assessment.application.dto.CreateAssessmentRequest;
import com.revature.lms.assessment.application.dto.OptionRequest;
import com.revature.lms.assessment.application.dto.QuestionRequest;
import com.revature.lms.assessment.config.AssessmentConfig;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.domain.entity.QuestionOption;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Converts between entities (database shape) and DTOs (API shape). Keeping this in one class means
 * entities never leak out of the API, and the "hide correct answers" rule lives in one place.
 * It needs the clock only to work out acceptingAttempts (the due date may have passed).
 */
@Component
public class AssessmentMapper {

    private final Clock clock;

    public AssessmentMapper(@Qualifier(AssessmentConfig.CLOCK) Clock clock) {
        this.clock = clock;
    }

    /** Request -> new DRAFT entity with all its questions and options. */
    public Assessment toNewAssessment(Long courseId, CreateAssessmentRequest request) {
        Assessment assessment = Assessment.builder().courseId(courseId).build();
        applyDetails(assessment, request);
        addQuestions(assessment, request.questions());
        return assessment;
    }

    /** Copies everything except the questions (title, description, scores, attempts, timing). */
    public void applyDetails(Assessment assessment, CreateAssessmentRequest request) {
        assessment.setTitle(request.title().trim());
        assessment.setDescription(request.description());
        assessment.setPassingScore(request.passingScore());
        assessment.setMaxAttempts(request.maxAttempts());
        assessment.setTimeLimitMinutes(request.timeLimitMinutes());
        assessment.setDueAt(request.dueAt());
    }

    /** Appends the questions in list order; addQuestion/addOption number the positions 1, 2, 3... */
    public void addQuestions(Assessment assessment, List<QuestionRequest> questionRequests) {
        for (QuestionRequest questionRequest : questionRequests) {
            Question question = Question.builder()
                    .prompt(questionRequest.prompt().trim())
                    .questionType(questionRequest.type())
                    .points(questionRequest.points())
                    .build();
            for (OptionRequest optionRequest : questionRequest.options()) {
                question.addOption(QuestionOption.builder()
                        .optionText(optionRequest.text().trim())
                        .correct(optionRequest.correct())
                        .build());
            }
            assessment.addQuestion(question);
        }
    }

    /**
     * Entity -> full response.
     *
     * @param showCorrectAnswers true for the course's trainer and admins; false for learners,
     *                           which sets every option's "correct" to null
     */
    public AssessmentResponse toResponse(Assessment assessment, boolean showCorrectAnswers) {
        return new AssessmentResponse(
                assessment.getId(),
                assessment.getCourseId(),
                assessment.getTitle(),
                assessment.getDescription(),
                assessment.getPassingScore(),
                assessment.getMaxAttempts(),
                assessment.getTimeLimitMinutes(),
                assessment.getDueAt(),
                assessment.getStatus(),
                assessment.acceptsNewAttempts(now()),
                assessment.getTotalPoints(),
                assessment.getPublishedAt(),
                assessment.getQuestions().stream()
                        .map(question -> toQuestionView(question, showCorrectAnswers))
                        .toList());
    }

    /** Entity -> list row (no questions). */
    public AssessmentSummaryResponse toSummary(Assessment assessment) {
        return new AssessmentSummaryResponse(
                assessment.getId(),
                assessment.getCourseId(),
                assessment.getTitle(),
                assessment.getStatus(),
                assessment.acceptsNewAttempts(now()),
                assessment.getPassingScore(),
                assessment.getMaxAttempts(),
                assessment.getTimeLimitMinutes(),
                assessment.getDueAt(),
                assessment.getQuestions().size(),
                assessment.getTotalPoints(),
                assessment.getPublishedAt());
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    private QuestionView toQuestionView(Question question, boolean showCorrectAnswers) {
        return new QuestionView(
                question.getId(),
                question.getPrompt(),
                question.getQuestionType(),
                question.getPoints(),
                question.getPosition(),
                question.getOptions().stream()
                        .map(option -> new OptionView(
                                option.getId(),
                                option.getOptionText(),
                                option.getPosition(),
                                showCorrectAnswers ? option.isCorrect() : null))
                        .toList());
    }
}
