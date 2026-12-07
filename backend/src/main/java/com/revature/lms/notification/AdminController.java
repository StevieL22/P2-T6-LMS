package com.revature.lms.notification;

import com.revature.lms.notification.NotificationDtos.AtRiskLearner;
import com.revature.lms.notification.NotificationDtos.AuditEntry;
import com.revature.lms.notification.NotificationDtos.BroadcastRequest;
import com.revature.lms.notification.NotificationDtos.BroadcastResponse;
import com.revature.lms.notification.NotificationDtos.CourseReport;
import com.revature.lms.notification.NotificationDtos.LearnerReport;
import com.revature.lms.notification.NotificationDtos.ReportSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Admin dashboard endpoints
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin reports", description = "Admin only reports and announcements")
public class AdminController {
    private static final Logger log = LoggerFactory.getLogger(AdminController.class);
    private final ReportService reportService;
    private final NotificationService notificationService;
    public AdminController(ReportService reportService, NotificationService notificationService) {
        this.reportService = reportService;
        this.notificationService = notificationService;
    }
    @GetMapping("/reports/summary")
    @Operation(summary = "LMS totals and rates")
    public ReportSummaryResponse getSummary() {
        return reportService.getSummary();
    }
    @GetMapping("/reports/at-risk")
    @Operation(summary = "Learners whose latest attempt failed")
    public List<AtRiskLearner> getAtRiskLearners() {
        return reportService.getAtRiskLearners();
    }
    @GetMapping("/reports/courses")
    @Operation(summary = "Enrolments and scores per course")
    public List<CourseReport> getCourseReports() {
        return reportService.getCourseReports();
    }
    @GetMapping("/reports/learners")
    @Operation(summary = "Enrolments and scores per learner")
    public List<LearnerReport> getLearnerReports() {
        return reportService.getLearnerReports();
    }
    @PostMapping("/notifications/broadcast")
    @Operation(summary = "Send an announcement with priority")
    public BroadcastResponse broadcast(
            @AuthenticationPrincipal(expression = "userId()") Long adminId,
            @Valid @RequestBody BroadcastRequest request
    ) {
        List<Long> recipients = reportService.findRecipients(request.audience(), request.userIds());
        int sent = notificationService.broadcast(recipients, request.priority(), request.title(), request.message());
        // Single learner means Notify
        boolean notify = request.userIds() != null && request.userIds().size() == 1 && sent == 1;
        String target = notify ? reportService.findUserName(recipients.get(0)) : "%d %s".formatted(sent, sent == 1 ? "user" : "users");
        String detail = "%s priority to %s: %s".formatted(request.priority(), target, request.title());
        reportService.recordAudit(adminId, notify ? "NOTIFY" : "BROADCAST", detail);
        log.info("Admin {} broadcast {}", adminId, detail);
        return new BroadcastResponse(sent);
    }
    @GetMapping("/audit")
    @Operation(summary = "Recent admin actions")
    public List<AuditEntry> getAuditLog(@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return reportService.getAuditLog(limit);
    }
}
