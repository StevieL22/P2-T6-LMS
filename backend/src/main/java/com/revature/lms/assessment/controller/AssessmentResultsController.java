package com.revature.lms.assessment.controller;

import com.revature.lms.assessment.dto.AssessmentDtos.AssessmentAttemptResponse;
import com.revature.lms.assessment.service.AssessmentResultsService;
import com.revature.lms.identity.security.LmsUserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Positive;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Quiz results for the course's trainer or an admin. */
@RestController
@SecurityRequirement(name = "bearerAuth")
public class AssessmentResultsController {

    private final AssessmentResultsService service;

    public AssessmentResultsController(AssessmentResultsService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/assessments/{assessmentId}/attempts")
    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
    @Operation(summary = "Every learner's attempts at an assessment (course trainer or admin), newest first")
    public List<AssessmentAttemptResponse> attempts(@PathVariable @Positive Long assessmentId,
                                                    @AuthenticationPrincipal LmsUserPrincipal actor) {
        return service.attemptsForAssessment(assessmentId, actor);
    }
}
