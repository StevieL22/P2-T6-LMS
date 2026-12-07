package com.revature.lms.common.exception;

import org.springframework.http.HttpStatus;

public class M4Exception extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public M4Exception(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public static M4Exception notFound(String code, String message) {
        return new M4Exception(HttpStatus.NOT_FOUND, code, message);
    }

    public static M4Exception forbidden(String code, String message) {
        return new M4Exception(HttpStatus.FORBIDDEN, code, message);
    }

    public static M4Exception conflict(String code, String message) {
        return new M4Exception(HttpStatus.CONFLICT, code, message);
    }

    public static M4Exception badRequest(String code, String message) {
        return new M4Exception(HttpStatus.BAD_REQUEST, code, message);
    }
}
