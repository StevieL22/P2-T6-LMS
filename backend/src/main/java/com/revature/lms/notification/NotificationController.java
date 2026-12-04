package com.revature.lms.notification;

import com.revature.lms.notification.Notification.Priority;
import com.revature.lms.notification.NotificationDtos.MarkAllReadResponse;
import com.revature.lms.notification.NotificationDtos.NotificationResponse;
import com.revature.lms.notification.NotificationDtos.PageResponse;
import com.revature.lms.notification.NotificationDtos.UnreadCountResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Endpoints for the signed in user
@RestController
@RequestMapping("/api/v1/notifications")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Notifications", description = "Signed in user's notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(summary = "List notifications newest first")
    public PageResponse<NotificationResponse> getNotifications(
            @AuthenticationPrincipal(expression = "userId()") Long userId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(required = false) Priority priority
    ) {
        return notificationService.getNotifications(userId, page, size, unreadOnly, priority);
    }

    @GetMapping("/top")
    @Operation(summary = "Most urgent unread first for the bell")
    public List<NotificationResponse> getTop(
            @AuthenticationPrincipal(expression = "userId()") Long userId,
            @RequestParam(defaultValue = "5") @Min(1) @Max(20) int limit
    ) {
        return notificationService.getTop(userId, limit);
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Unread and high priority counts")
    public UnreadCountResponse getUnreadCount(@AuthenticationPrincipal(expression = "userId()") Long userId) {
        return notificationService.getUnreadCount(userId);
    }

    @PatchMapping("/{notificationId}/read")
    @Operation(summary = "Mark one notification as read")
    public NotificationResponse markAsRead(
            @AuthenticationPrincipal(expression = "userId()") Long userId,
            @PathVariable Long notificationId
    ) {
        return notificationService.markAsRead(userId, notificationId);
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Mark all notifications as read")
    public MarkAllReadResponse markAllAsRead(@AuthenticationPrincipal(expression = "userId()") Long userId) {
        return new MarkAllReadResponse(notificationService.markAllAsRead(userId));
    }
}
