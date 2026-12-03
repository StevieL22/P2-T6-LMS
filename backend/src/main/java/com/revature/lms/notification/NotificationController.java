package com.revature.lms.notification;

import com.revature.lms.notification.NotificationDtos.MarkAllReadResponse;
import com.revature.lms.notification.NotificationDtos.NotificationResponse;
import com.revature.lms.notification.NotificationDtos.PageResponse;
import com.revature.lms.notification.NotificationDtos.UnreadCountResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

// Signed-in user's own notifications; userId comes from M1's LmsUserPrincipal
@RestController
@RequestMapping("/api/v1/notifications")
@SecurityRequirement(name = "bearerAuth")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public PageResponse<NotificationResponse> getNotifications(
            @AuthenticationPrincipal(expression = "userId()") Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "false") boolean unreadOnly
    ) {
        return notificationService.getNotifications(userId, page, size, unreadOnly);
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse getUnreadCount(@AuthenticationPrincipal(expression = "userId()") Long userId) {
        return new UnreadCountResponse(notificationService.getUnreadCount(userId));
    }

    @PatchMapping("/{notificationId}/read")
    public NotificationResponse markAsRead(
            @AuthenticationPrincipal(expression = "userId()") Long userId,
            @PathVariable Long notificationId
    ) {
        return notificationService.markAsRead(userId, notificationId);
    }

    @PatchMapping("/read-all")
    public MarkAllReadResponse markAllAsRead(@AuthenticationPrincipal(expression = "userId()") Long userId) {
        return new MarkAllReadResponse(notificationService.markAllAsRead(userId));
    }

    // Runs before M1's catch-all handler, so a 404 stays a 404
    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail handleStatus(ResponseStatusException exception) {
        return ProblemDetail.forStatusAndDetail(exception.getStatusCode(), exception.getReason());
    }
}
