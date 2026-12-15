package com.studio.api.error;

import org.springframework.http.HttpStatus;

public class Problem extends RuntimeException {
    public final HttpStatus status;
    public Problem(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
    public static Problem bad(String message) {
        return new Problem(HttpStatus.BAD_REQUEST, message);
    }
    public static Problem missing() {
        return new Problem(HttpStatus.NOT_FOUND, "Запись не найдена");
    }
    public static Problem conflict(String message) {
        return new Problem(HttpStatus.CONFLICT, message);
    }
    public static Problem denied() {
        return new Problem(HttpStatus.FORBIDDEN, "Доступ запрещён");
    }
    public static Problem unauthorized() {
        return new Problem(HttpStatus.UNAUTHORIZED, "Проверьте данные входа или войдите снова");
    }
}
