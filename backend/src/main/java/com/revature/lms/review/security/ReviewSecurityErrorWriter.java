package com.revature.lms.review.security;

import com.revature.lms.review.presentation.ReviewErrorResponse;
import com.revature.lms.review.presentation.ReviewTraceIds;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;

/**
 * Writes 401 / 403 from my security chain in the same JSON format as ReviewExceptionHandler,
 * because these errors happen in the filter chain before any controller runs.
 *  401 UNAUTHENTICATED = no token, bad/expired token, or the user no longer exists / is inactive.
 *  403 ACCESS_DENIED   = valid token, but the role may not call this endpoint.
 */
@Component
public class ReviewSecurityErrorWriter {

    private final ObjectMapper objectMapper;

    public ReviewSecurityErrorWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void unauthorized(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        write(request, response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                "Sign in first: the access token is missing, invalid or expired.");
    }

    public void forbidden(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        write(request, response, HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                "Your role is not allowed to do this.");
    }

    private void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String code,
                       String message) throws IOException {
        String traceId = ReviewTraceIds.resolve(request, response);
        ReviewErrorResponse body = new ReviewErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(),
                code, message, request.getRequestURI(), Map.of(), traceId);
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
