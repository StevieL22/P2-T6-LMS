package com.revature.lms.assessment.controller;

import com.revature.lms.assessment.dto.AssessmentDtos.AssessmentResponse;
import com.revature.lms.assessment.dto.AssessmentDtos.AssessmentSummaryResponse;
import com.revature.lms.assessment.dto.AssessmentDtos.AttemptResultResponse;
import com.revature.lms.assessment.dto.AssessmentDtos.CreateAssessmentRequest;
import com.revature.lms.assessment.dto.AssessmentDtos.SubmitAttemptRequest;
import com.revature.lms.assessment.service.AssessmentService;
import com.revature.lms.identity.security.LmsUserPrincipal;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@SecurityRequirement(name = "bearerAuth")
public class AssessmentController {

    private final AssessmentService service;

    public AssessmentController(AssessmentService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/courses/{courseId}/assessments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
    public AssessmentResponse create(@PathVariable @Positive Long courseId,
                                     @Valid @RequestBody CreateAssessmentRequest request,
                                     @AuthenticationPrincipal LmsUserPrincipal actor) {
        return service.create(courseId, request, actor);
    }

    @PatchMapping("/api/v1/assessments/{assessmentId}/publish")
    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
    public AssessmentResponse publish(@PathVariable @Positive Long assessmentId,
                                      @AuthenticationPrincipal LmsUserPrincipal actor) {
        return service.publish(assessmentId, actor);
    }

    @GetMapping("/api/v1/courses/{courseId}/assessments")
    @PreAuthorize("hasAnyRole('LEARNER', 'TRAINER', 'ADMIN')")
    public List<AssessmentSummaryResponse> listForCourse(@PathVariable @Positive Long courseId,
                                                         @AuthenticationPrincipal LmsUserPrincipal actor) {
        return service.listForCourse(courseId, actor);
    }

    @GetMapping("/api/v1/assessments/{assessmentId}")
    @PreAuthorize("hasAnyRole('LEARNER', 'TRAINER', 'ADMIN')")
    public AssessmentResponse getAssessment(@PathVariable @Positive Long assessmentId,
                                            @AuthenticationPrincipal LmsUserPrincipal actor) {
        return service.getAssessment(assessmentId, actor);
    }

    @PostMapping("/api/v1/assessments/{assessmentId}/attempts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('LEARNER')")
    public AttemptResultResponse submit(@PathVariable @Positive Long assessmentId,
                                        @Valid @RequestBody SubmitAttemptRequest request,
                                        @AuthenticationPrincipal LmsUserPrincipal learner) {
        return service.submit(assessmentId, request, learner);
    }

    @GetMapping("/api/v1/assessments/{assessmentId}/attempts/me")
    @PreAuthorize("hasRole('LEARNER')")
    public List<AttemptResultResponse> myAttempts(@PathVariable @Positive Long assessmentId,
                                                 @AuthenticationPrincipal LmsUserPrincipal learner) {
        return service.myAttempts(assessmentId, learner);
    }

    @GetMapping("/api/v1/attempts/{attemptId}")
    @PreAuthorize("hasAnyRole('LEARNER', 'TRAINER', 'ADMIN')")
    public AttemptResultResponse getAttempt(@PathVariable @Positive Long attemptId,
                                           @AuthenticationPrincipal LmsUserPrincipal actor) {
        return service.getAttempt(attemptId, actor);
    }
}
