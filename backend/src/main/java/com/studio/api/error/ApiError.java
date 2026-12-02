package com.studio.api.error;

import org.springframework.http.HttpStatus;

public class ApiError extends RuntimeException {
    private final HttpStatus status;

    public ApiError(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() { return status; }

    public static ApiError bad(String message) { return new ApiError(HttpStatus.BAD_REQUEST, message); }
    public static ApiError missing(String message) { return new ApiError(HttpStatus.NOT_FOUND, message); }
    public static ApiError conflict(String message) { return new ApiError(HttpStatus.CONFLICT, message); }
    public static ApiError unauthorized() { return new ApiError(HttpStatus.UNAUTHORIZED, "Неверные учётные данные или сессия истекла"); }
}
