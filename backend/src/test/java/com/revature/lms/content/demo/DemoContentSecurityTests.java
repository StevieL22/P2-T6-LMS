package com.revature.lms.content.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.InetAddress;

import com.revature.lms.content.controller.ContentController;
import com.revature.lms.content.service.ContentService;
import com.revature.lms.content.service.ProgressService;

import io.swagger.v3.oas.models.Operation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.server.ConfigurableWebServerFactory;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.method.HandlerMethod;

@WebMvcTest(controllers = ContentController.class, properties = {
    "M3_DEMO_TRAINER_PASSWORD=trainer-test-only",
    "M3_DEMO_LEARNER_PASSWORD=learner-test-only"
})
@Import({DemoContentSecurity.class, DemoOpenApi.class})
@ActiveProfiles({"dev", "m3-demo"})
class DemoContentSecurityTests {

    private static final String CONTENT = "/api/v1/courses/1/content";

    @Autowired MockMvc mvc;
    @MockitoBean ContentService content;
    @MockitoBean ProgressService progress;

    @Test
    void demoRouteRequiresValidCredentialsAndLeavesUnrelatedPathsClosed() throws Exception {
        mvc.perform(get(CONTENT)).andExpect(status().isUnauthorized());
        mvc.perform(get(CONTENT).with(httpBasic("m3-trainer", "wrong"))).andExpect(status().isUnauthorized());
        mvc.perform(get(CONTENT).with(httpBasic("m3-trainer", "trainer-test-only"))).andExpect(status().isOk());
        mvc.perform(get("/actuator/env").with(httpBasic("m3-trainer", "trainer-test-only")))
                .andExpect(status().isForbidden());
    }

    @Test
    void demoUsesLoopbackDistinctPasswordsAndItsOwnSwaggerScheme() throws Exception {
        var security = new DemoContentSecurity();
        var server = mock(ConfigurableWebServerFactory.class);
        security.m3DemoLoopback().customize(server);
        verify(server).setAddress(InetAddress.getLoopbackAddress());
        assertThatThrownBy(() -> security.m3DemoSecurity(null, "", "example")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> security.m3DemoSecurity(null, "same", "same")).isInstanceOf(IllegalArgumentException.class);

        var openApi = new DemoOpenApi();
        var controller = new ContentController(content, progress);
        var handler = new HandlerMethod(controller, ContentController.class.getMethod("content", long.class, Authentication.class));
        var operation = openApi.m3DemoOperations().customize(new Operation(), handler);
        assertThat(openApi.m3DemoOpenApi().getComponents().getSecuritySchemes()).containsKey("m3DemoBasic");
        assertThat(operation.getSecurity()).singleElement().satisfies(requirement -> assertThat(requirement).containsKey("m3DemoBasic"));
    }
}
