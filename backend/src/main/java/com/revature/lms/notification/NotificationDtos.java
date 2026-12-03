package com.revature.lms.notification;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.List;
import java.util.function.Function;

// Response shapes for M6, matching frontend types/notification.ts and types/report.ts
public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationResponse(
            Long notificationId,
            Long recipientId,
            String title,
            String message,
            NotificationType notificationType,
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
                    n.isRead(),
                    n.getReadAt(),
                    n.getCreatedAt()
            );
        }
    }

    // Flat page shape the frontend expects (not Spring's nested one)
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

    public record UnreadCountResponse(long count) {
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
}
