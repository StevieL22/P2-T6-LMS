package com.revature.lms.content.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

class ContentPermissionsTests {

    @Test
    void deniesAnonymousAccessAndFailsClosedWithoutAnIntegrationAdapter() {
        var permissions = new ContentPermissions(new DefaultListableBeanFactory().getBeanProvider(ContentAccess.class));
        assertThatThrownBy(() -> permissions.editorView(1, null)).isInstanceOfSatisfying(ContentException.class,
                error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
        var authenticated = UsernamePasswordAuthenticationToken.authenticated("test", "", List.of());
        assertThatThrownBy(() -> permissions.editorView(1, authenticated)).isInstanceOfSatisfying(ContentException.class,
                error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }
}
