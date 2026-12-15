package com.studio.api.error;

import java.util.*;
import org.slf4j.MDC;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.dao.*;
import org.springframework.web.ErrorResponse;
import org.springframework.security.access.AccessDeniedException;

@RestControllerAdvice
public class Errors {
    public static Map<String, Object> body(int status, String message) {
        return Map.of("status", status, "message", message, "correlationId",
                Objects.toString(MDC.get("correlationId"), ""));
    }
    @ExceptionHandler(Exception.class)
    ResponseEntity<?> handle(Exception e) {
        HttpStatusCode status = HttpStatus.INTERNAL_SERVER_ERROR;
        String message = "Внутренняя ошибка сервера";
        if (e instanceof Problem p) {
            status = p.status;
            message = p.getMessage();
        } else if (e instanceof OptimisticLockingFailureException
                || e instanceof DataIntegrityViolationException) {
            status = HttpStatus.CONFLICT;
            message = "Конфликт версии или уникального значения";
        } else if (e instanceof AccessDeniedException) {
            status = HttpStatus.FORBIDDEN;
            message = "Доступ запрещён";
        } else if (e instanceof MethodArgumentNotValidException v) {
            status = HttpStatus.BAD_REQUEST;
            var field = v.getBindingResult().getFieldError();
            message = field == null ? "Проверьте данные" : "Проверьте поле " + field.getField();
        } else if (e instanceof ErrorResponse r) {
            status = r.getStatusCode();
            message = "Некорректный запрос";
        } else if (e instanceof org.springframework.beans.TypeMismatchException
                || e instanceof org.springframework.http.converter.HttpMessageNotReadableException
                || e instanceof IllegalArgumentException) {
            status = HttpStatus.BAD_REQUEST;
            message = "Недопустимое значение";
        } else {
            org.slf4j.LoggerFactory.getLogger(Errors.class).error("Ошибка обработки запроса", e);
        }
        return ResponseEntity.status(status).body(body(status.value(), message));
    }
}
