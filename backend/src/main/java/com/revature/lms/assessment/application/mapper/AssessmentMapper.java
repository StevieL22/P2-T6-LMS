package com.revature.lms.assessment.application.mapper;

import com.revature.lms.assessment.application.dto.AssessmentResponse;
import com.revature.lms.assessment.application.dto.AssessmentResponse.OptionView;
import com.revature.lms.assessment.application.dto.AssessmentResponse.QuestionView;
import com.revature.lms.assessment.application.dto.AssessmentSummaryResponse;
import com.revature.lms.assessment.application.dto.CreateAssessmentRequest;
import com.revature.lms.assessment.application.dto.OptionRequest;
import com.revature.lms.assessment.application.dto.QuestionRequest;
import com.revature.lms.assessment.domain.entity.Assessment;
import com.revature.lms.assessment.domain.entity.Question;
import com.revature.lms.assessment.domain.entity.QuestionOption;
import org.springframework.stereotype.Component;

/**
 * Converts between entities (database shape) and DTOs (API shape). Keeping this in one class means
 * entities never leak out of the API, and the "hide correct answers" rule lives in one place.
 */
@Component
public class AssessmentMapper {

    /** Request -> new DRAFT entity. Positions are numbered by addQuestion/addOption. */
    public Assessment toNewAssessment(Long courseId, CreateAssessmentRequest request) {
        Assessment assessment = Assessment.builder()
                .courseId(courseId)
                .title(request.title().trim())
                .description(request.description())
                .passingScore(request.passingScore())
                .maxAttempts(request.maxAttempts())
                .build();
        for (QuestionRequest questionRequest : request.questions()) {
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
        return assessment;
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
                assessment.getStatus(),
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
                assessment.getPassingScore(),
                assessment.getMaxAttempts(),
                assessment.getQuestions().size(),
                assessment.getTotalPoints(),
                assessment.getPublishedAt());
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
