package com.revature.lms.assessment.presentation;

import jakarta.servlet.http.HttpServletRequest;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * The one error format of the assessment API (also used for 401/403 from the security chain):
 * timestamp, status, code (machine-readable), message (human-readable), path, fieldErrors, traceId.
 */
public record ApiError(
        OffsetDateTime timestamp,
        int status,
        String code,
        String message,
        String path,
        List<FieldError> fieldErrors,
        String traceId
) {

    public static final String TRACE_HEADER = "X-Trace-Id";

    /** Only short, plain ids are echoed back, so a caller can't inject text into our logs or responses. */
    private static final Pattern SAFE_TRACE_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    public record FieldError(String field, String message) {
    }

    public static ApiError of(int status, String code, String message, HttpServletRequest request) {
        return of(status, code, message, request, List.of());
    }

    public static ApiError of(int status, String code, String message, HttpServletRequest request,
                              List<FieldError> fieldErrors) {
        return new ApiError(OffsetDateTime.now(ZoneOffset.UTC), status, code, message,
                request.getRequestURI(), fieldErrors, traceId(request));
    }

    /** The caller's X-Trace-Id if it is safe, otherwise a new random id. */
    static String traceId(HttpServletRequest request) {
        String incoming = request.getHeader(TRACE_HEADER);
        return incoming != null && SAFE_TRACE_ID.matcher(incoming).matches() ? incoming : UUID.randomUUID().toString();
    }
}
