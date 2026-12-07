package com.revature.lms.notification;

import com.revature.lms.notification.Notification.Priority;
import com.revature.lms.notification.NotificationDtos.AtRiskLearner;
import com.revature.lms.notification.NotificationDtos.AuditEntry;
import com.revature.lms.notification.NotificationDtos.Audience;
import com.revature.lms.notification.NotificationDtos.CourseReport;
import com.revature.lms.notification.NotificationDtos.LearnerReport;
import com.revature.lms.notification.NotificationDtos.NotificationResponse;
import com.revature.lms.notification.NotificationDtos.PageResponse;
import com.revature.lms.notification.NotificationDtos.ReportSummaryResponse;
import com.revature.lms.notification.NotificationDtos.UnreadCountResponse;
import com.revature.lms.notification.NotificationDtos.UsersByRole;
import com.revature.lms.identity.repository.UserRepository;
import com.revature.lms.identity.application.service.UserRoleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Controllers and security with mocks
@WebMvcTest(controllers = {NotificationController.class, AdminController.class})
class NotificationApiTest {
    // Mimics M1's LmsUserPrincipal
    public record TestUser(Long userId) {
    }
    // Enables @PreAuthorize for tests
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
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private UserRoleService userRoleService;

    private static RequestPostProcessor signedIn(Long userId, String role) {
        return authentication(new UsernamePasswordAuthenticationToken(
                new TestUser(userId), null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
    private static NotificationResponse sample(Long id, boolean read) {
        return new NotificationResponse(id, 7L, "Quiz passed", "You passed SQL Basics with 90%.",
                NotificationType.ATTEMPT_GRADED, Priority.HIGH, read, read ? Instant.parse("2026-12-01T10:00:00Z") : null,
                Instant.parse("2026-12-01T09:00:00Z"));
    }
    @Test
    void listsTheSignedInUsersNotifications() throws Exception {
        when(notificationService.getNotifications(7L, 1, 5, true, null))
                .thenReturn(new PageResponse<>(List.of(sample(3L, false)), 1, 5, 6, 2));

        mockMvc.perform(get("/api/v1/notifications?page=1&size=5&unreadOnly=true").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].notificationId").value(3))
                .andExpect(jsonPath("$.content[0].isRead").value(false))
                .andExpect(jsonPath("$.content[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.content[0].notificationType").value("ATTEMPT_GRADED"))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-12-01T09:00:00Z"))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(2));
    }
    @Test
    void usesDefaultPaging() throws Exception {
        when(notificationService.getNotifications(7L, 0, 10, false, null))
                .thenReturn(new PageResponse<>(List.of(), 0, 10, 0, 1));

        mockMvc.perform(get("/api/v1/notifications").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isOk());

        verify(notificationService).getNotifications(7L, 0, 10, false, null);
    }
    @Test
    void returnsTheUnreadCount() throws Exception {
        when(notificationService.getUnreadCount(7L)).thenReturn(new UnreadCountResponse(3, 1));

        mockMvc.perform(get("/api/v1/notifications/unread-count").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(3))
                .andExpect(jsonPath("$.highCount").value(1));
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
    @Test
    void filtersByPriority() throws Exception {
        when(notificationService.getNotifications(7L, 0, 10, false, Priority.HIGH))
                .thenReturn(new PageResponse<>(List.of(sample(3L, false)), 0, 10, 1, 1));

        mockMvc.perform(get("/api/v1/notifications?priority=HIGH").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }
    @Test
    void returnsTopForTheBell() throws Exception {
        when(notificationService.getTop(7L, 5)).thenReturn(List.of(sample(3L, false)));

        mockMvc.perform(get("/api/v1/notifications/top").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].priority").value("HIGH"));
    }
    @Test
    void badPagingOrPriorityIs400() throws Exception {
        mockMvc.perform(get("/api/v1/notifications?size=500").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/notifications?priority=URGENT").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isBadRequest());
    }
    @Test
    void adminSeesAtRiskLearners() throws Exception {
        when(reportService.getAtRiskLearners()).thenReturn(List.of(
                new AtRiskLearner(9L, "Sam", "Lee", 4L, "SQL Final", 40, 70, 2, 3, 1, null)));

        mockMvc.perform(get("/api/v1/admin/reports/at-risk").with(signedIn(1L, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].firstName").value("Sam"))
                .andExpect(jsonPath("$[0].attemptsLeft").value(1));
    }
    @Test
    void adminBroadcastsToAnAudience() throws Exception {
        when(reportService.findRecipients(Audience.LEARNER, null)).thenReturn(List.of(5L, 6L));
        when(notificationService.broadcast(List.of(5L, 6L), Priority.HIGH, "Maintenance", "Tonight at 10")).thenReturn(2);

        mockMvc.perform(post("/api/v1/admin/notifications/broadcast").with(signedIn(1L, "ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"audience":"LEARNER","priority":"HIGH","title":"Maintenance","message":"Tonight at 10"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sent").value(2));

        verify(reportService).recordAudit(1L, "BROADCAST", "HIGH priority to 2 users: Maintenance");
    }
    @Test
    void notifyingOneLearnerAuditsTheirName() throws Exception {
        when(reportService.findRecipients(null, List.of(9L))).thenReturn(List.of(9L));
        when(reportService.findUserName(9L)).thenReturn("Sam Lee");
        when(notificationService.broadcast(List.of(9L), Priority.HIGH, "Quiz help", "One try left")).thenReturn(1);

        mockMvc.perform(post("/api/v1/admin/notifications/broadcast").with(signedIn(1L, "ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userIds":[9],"priority":"HIGH","title":"Quiz help","message":"One try left"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sent").value(1));

        verify(reportService).recordAudit(1L, "NOTIFY", "HIGH priority to Sam Lee: Quiz help");
    }
    @Test
    void broadcastNeedsATarget() throws Exception {
        mockMvc.perform(post("/api/v1/admin/notifications/broadcast").with(signedIn(1L, "ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"priority":"HIGH","title":"Hi","message":"Hello"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Choose an audience or user ids"));

        verify(notificationService, never()).broadcast(anyList(), any(), any(), any());
        verify(reportService, never()).recordAudit(any(), anyString(), anyString());
    }
    @Test
    void nonAdminCannotBroadcast() throws Exception {
        mockMvc.perform(post("/api/v1/admin/notifications/broadcast").with(signedIn(7L, "LEARNER")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"audience":"ALL","priority":"LOW","title":"Hi","message":"Hello"}
                                """))
                .andExpect(status().isForbidden());
    }
    @Test
    void adminSeesCourseAndLearnerReports() throws Exception {
        when(reportService.getCourseReports()).thenReturn(List.of(
                new CourseReport(1L, "SQL Basics", "PUBLISHED", "Tia Ray", 2, 1, 50.0, 2, 70.0, 50.0)));
        when(reportService.getLearnerReports()).thenReturn(List.of(
                new LearnerReport(3L, "Ada", "Lovelace", "ada@lms.com", 2, 1, 2, 75.0, 100.0)));

        mockMvc.perform(get("/api/v1/admin/reports/courses").with(signedIn(1L, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainerName").value("Tia Ray"))
                .andExpect(jsonPath("$[0].completionRatePercent").value(50.0));
        mockMvc.perform(get("/api/v1/admin/reports/learners").with(signedIn(1L, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("ada@lms.com"))
                .andExpect(jsonPath("$[0].averageScore").value(75.0));
    }
    @Test
    void nonAdminCannotSeeCourseOrLearnerReports() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reports/courses").with(signedIn(2L, "TRAINER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/reports/learners").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isForbidden());
    }
    @Test
    void adminReadsTheAuditLog() throws Exception {
        when(reportService.getAuditLog(5)).thenReturn(List.of(new AuditEntry(
                4L, 1L, "Ada Admin", "BROADCAST", "LOW priority to 3 users: Hi", Instant.parse("2026-12-04T15:00:00Z"))));

        mockMvc.perform(get("/api/v1/admin/audit?limit=5").with(signedIn(1L, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].adminName").value("Ada Admin"))
                .andExpect(jsonPath("$[0].action").value("BROADCAST"));
        mockMvc.perform(get("/api/v1/admin/audit?limit=500").with(signedIn(1L, "ADMIN")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/admin/audit").with(signedIn(7L, "LEARNER")))
                .andExpect(status().isForbidden());
    }
}
