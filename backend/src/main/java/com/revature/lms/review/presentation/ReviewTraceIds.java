package com.revature.lms.review.presentation;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Trace id for error responses: the caller's X-Trace-Id header if it is safe (letters, digits, dashes,
 * max 64), otherwise a new UUID. It is echoed in the X-Trace-Id response header so a user can quote it.
 */
public final class ReviewTraceIds {

    public static final String HEADER = "X-Trace-Id";
    private static final String ATTRIBUTE = ReviewTraceIds.class.getName();
    private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9-]{1,64}");

    public static String resolve(HttpServletRequest request, HttpServletResponse response) {
        Object existing = request.getAttribute(ATTRIBUTE);
        String traceId;
        if (existing instanceof String id) {
            traceId = id;
        } else {
            String incoming = request.getHeader(HEADER);
            traceId = incoming != null && SAFE.matcher(incoming).matches() ? incoming : UUID.randomUUID().toString();
            request.setAttribute(ATTRIBUTE, traceId);
        }
        if (response != null) {
            response.setHeader(HEADER, traceId);
        }
        return traceId;
    }

    private ReviewTraceIds() {
    }
}
