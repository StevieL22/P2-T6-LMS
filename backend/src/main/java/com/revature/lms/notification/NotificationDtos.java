package com.revature.lms.notification;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.revature.lms.notification.Notification.Priority;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.List;
import java.util.function.Function;

// M6 API response shapes
public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationResponse(
            Long notificationId,
            Long recipientId,
            String title,
            String message,
            NotificationType notificationType,
            Priority priority,
            @JsonProperty("isRead") boolean isRead,
            Instant readAt,
            Instant createdAt
    ) {
        static NotificationResponse from(Notification n) {
            return new NotificationResponse(
                    n.getNotificationId(),
                    n.getRecipientId(),
                    n.getTitle(),
                    n.getMessage(),
                    n.getNotificationType(),
                    n.getPriority(),
                    n.isRead(),
                    n.getReadAt(),
                    n.getCreatedAt()
            );
        }
    }

    // Flat page shape for frontend
    public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
        static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> mapper) {
            return new PageResponse<>(
                    page.getContent().stream().map(mapper).toList(),
                    page.getNumber(),
                    page.getSize(),
                    page.getTotalElements(),
                    Math.max(1, page.getTotalPages())
            );
        }
    }

    public record UnreadCountResponse(long count, long highCount) {
    }

    public record MarkAllReadResponse(int updated) {
    }

    public record UsersByRole(
            @JsonProperty("ADMIN") long admin,
            @JsonProperty("TRAINER") long trainer,
            @JsonProperty("LEARNER") long learner
    ) {
    }

    public record ReportSummaryResponse(
            long totalUsers,
            UsersByRole usersByRole,
            long totalCourses,
            long publishedCourses,
            long totalEnrolments,
            long activeEnrolments,
            long completedEnrolments,
            double completionRatePercent,
            long assessmentAttempts,
            double passRatePercent,
            Instant generatedAt
    ) {
    }

    public enum Audience { ALL, ADMIN, TRAINER, LEARNER }

    // Audience or specific user ids
    public record BroadcastRequest(
            Audience audience,
            List<Long> userIds,
            @NotNull Priority priority,
            @NotBlank @Size(max = 120) String title,
            @NotBlank @Size(max = 500) String message
    ) {
        @AssertTrue(message = "Choose an audience or user ids")
        public boolean isTargeted() {
            return audience != null || (userIds != null && !userIds.isEmpty());
        }
    }

    public record BroadcastResponse(int sent) {
    }

    // Learner whose latest attempt failed
    public record AtRiskLearner(
            Long userId,
            String firstName,
            String lastName,
            Long assessmentId,
            String assessmentTitle,
            long lastScore,
            long passingScore,
            long attemptsUsed,
            long maxAttempts,
            long attemptsLeft,
            Instant notifiedAt
    ) {
    }

    // One row per active course
    public record CourseReport(
            Long courseId,
            String name,
            String status,
            String trainerName,
            long enrolments,
            long completed,
            double completionRatePercent,
            long attempts,
            double averageScore,
            double passRatePercent
    ) {
    }

    // One row per active learner
    public record LearnerReport(
            Long userId,
            String firstName,
            String lastName,
            String email,
            long enrolments,
            long completed,
            long attempts,
            double averageScore,
            double passRatePercent
    ) {
    }

    // One saved admin action
    public record AuditEntry(
            Long auditId,
            Long adminId,
            String adminName,
            String action,
            String detail,
            Instant createdAt
    ) {
    }
}
