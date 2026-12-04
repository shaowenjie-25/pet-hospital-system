package com.pawcare.common;

import org.springframework.http.HttpStatus;

public class BizException extends RuntimeException {
    private final int status;
    private final int code;

    public BizException(int status, int code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int getStatus() {
        return status;
    }

    public int getCode() {
        return code;
    }

    public static BizException badRequest(String message) {
        return new BizException(HttpStatus.BAD_REQUEST.value(), 40001, message);
    }

    public static BizException unauthorized(String message) {
        return new BizException(HttpStatus.UNAUTHORIZED.value(), 40101, message);
    }

    public static BizException forbidden(String message) {
        return new BizException(HttpStatus.FORBIDDEN.value(), 40301, message);
    }

    public static BizException notFound(String message) {
        return new BizException(HttpStatus.NOT_FOUND.value(), 40401, message);
    }

    public static BizException conflict(int code, String message) {
        return new BizException(HttpStatus.CONFLICT.value(), code, message);
    }
}
