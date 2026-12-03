package com.revature.lms.notification;

import com.revature.lms.notification.NotificationDtos.NotificationResponse;
import com.revature.lms.notification.NotificationDtos.PageResponse;
import com.revature.lms.notification.NotificationDtos.ReportSummaryResponse;
import com.revature.lms.notification.NotificationDtos.UsersByRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Controllers and security only; services are mocked
@WebMvcTest(controllers = {NotificationController.class, ReportController.class})
class NotificationApiTest {

    // Same shape as M1's LmsUserPrincipal, so userId() resolves the same way
    public record TestUser(Long userId) {
    }

    // Turns on @PreAuthorize, which M1's security config does in the app
    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurityConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService notificationService;

    @MockitoBean
    private ReportService reportService;

    private static RequestPostProcessor signedIn(Long userId, String role) {
        return authentication(new UsernamePasswordAuthenticationToken(
                new TestUser(userId), null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private static NotificationResponse sample(Long id, boolean read) {
        return new NotificationResponse(id, 7L, "Quiz passed", "You passed SQL Basics with 90%.",
                NotificationType.ATTEMPT_GRADED, read, read ? Instant.parse("2026-12-01T10:00:00Z") : null,
                Instant.parse("2026-12-01T09:00:00Z"));
    }

    @Test
    void listsTheSignedInUsersNotifications() throws Exception {
        when(notificationService.getNotifications(7L, 1, 5, true))
                .thenReturn(new PageResponse<>(List.of(sample(3L, false)), 1, 5, 6, 2));

        mockMvc.perform(get("/api/v1/notifications?page=1&size=5&unreadOnly=true").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].notificationId").value(3))
                .andExpect(jsonPath("$.content[0].isRead").value(false))
                .andExpect(jsonPath("$.content[0].notificationType").value("ATTEMPT_GRADED"))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-12-01T09:00:00Z"))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void usesDefaultPaging() throws Exception {
        when(notificationService.getNotifications(7L, 0, 10, false))
                .thenReturn(new PageResponse<>(List.of(), 0, 10, 0, 1));

        mockMvc.perform(get("/api/v1/notifications").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isOk());

        verify(notificationService).getNotifications(7L, 0, 10, false);
    }

    @Test
    void returnsTheUnreadCount() throws Exception {
        when(notificationService.getUnreadCount(7L)).thenReturn(3L);

        mockMvc.perform(get("/api/v1/notifications/unread-count").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(3));
    }

    @Test
    void marksOneAsRead() throws Exception {
        when(notificationService.markAsRead(7L, 3L)).thenReturn(sample(3L, true));

        mockMvc.perform(patch("/api/v1/notifications/3/read").with(signedIn(7L, "LEARNER")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isRead").value(true));
    }

    @Test
    void unknownNotificationIs404() throws Exception {
        when(notificationService.markAsRead(7L, 99L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification 99 not found"));

        mockMvc.perform(patch("/api/v1/notifications/99/read").with(signedIn(7L, "LEARNER")).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Notification 99 not found"));
    }

    @Test
    void marksAllAsRead() throws Exception {
        when(notificationService.markAllAsRead(7L)).thenReturn(4);

        mockMvc.perform(patch("/api/v1/notifications/read-all").with(signedIn(7L, "LEARNER")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(4));
    }

    @Test
    void signedOutIs401() throws Exception {
        mockMvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminGetsTheReportSummary() throws Exception {
        when(reportService.getSummary()).thenReturn(new ReportSummaryResponse(
                40, new UsersByRole(2, 6, 32), 12, 9, 95, 64, 31, 32.6, 140, 71.4,
                Instant.parse("2026-12-03T12:00:00Z")));

        mockMvc.perform(get("/api/v1/admin/reports/summary").with(signedIn(1L, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(40))
                .andExpect(jsonPath("$.usersByRole.ADMIN").value(2))
                .andExpect(jsonPath("$.usersByRole.LEARNER").value(32))
                .andExpect(jsonPath("$.completionRatePercent").value(32.6));
    }

    @Test
    void nonAdminCannotSeeReports() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reports/summary").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isForbidden());
    }
}
