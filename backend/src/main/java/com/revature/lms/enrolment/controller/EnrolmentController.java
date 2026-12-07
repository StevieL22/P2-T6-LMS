package com.revature.lms.enrolment.controller;

import com.revature.lms.common.dto.M4PageResponse;
import com.revature.lms.enrolment.dto.EnrolmentResponse;
import com.revature.lms.enrolment.service.EnrolmentService;
import com.revature.lms.identity.security.LmsUserPrincipal;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@SecurityRequirement(name = "bearerAuth")
public class EnrolmentController {

    private final EnrolmentService service;

    public EnrolmentController(EnrolmentService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/courses/{courseId}/enrolments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('LEARNER')")
    public EnrolmentResponse enrol(@PathVariable @Positive Long courseId,
                                   @AuthenticationPrincipal LmsUserPrincipal learner) {
        return service.enrol(courseId, learner);
    }

    @GetMapping("/api/v1/enrolments/me")
    @PreAuthorize("hasRole('LEARNER')")
    public M4PageResponse<EnrolmentResponse> myEnrolments(
            @AuthenticationPrincipal LmsUserPrincipal learner,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.myEnrolments(learner, page, size);
    }

    @GetMapping("/api/v1/enrolments/{enrolmentId}")
    @PreAuthorize("hasAnyRole('LEARNER', 'TRAINER', 'ADMIN')")
    public EnrolmentResponse getEnrolment(@PathVariable @Positive Long enrolmentId,
                                          @AuthenticationPrincipal LmsUserPrincipal actor) {
        return service.getEnrolment(enrolmentId, actor);
    }

    @GetMapping("/api/v1/courses/{courseId}/enrolments")
    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN')")
    public M4PageResponse<EnrolmentResponse> courseEnrolments(
            @PathVariable @Positive Long courseId,
            @AuthenticationPrincipal LmsUserPrincipal actor,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.courseEnrolments(courseId, actor, page, size);
    }
}
