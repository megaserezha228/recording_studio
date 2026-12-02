package com.studio.api.error;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class ApiErrors {
    public record Body(int status, String message, String correlationId) {}

    public static Body body(int status, String message, HttpServletRequest request) {
        return new Body(status, message, (String) request.getAttribute("correlationId"));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Body> handle(Exception error, HttpServletRequest request) {
        int status = 400;
        String message = "Проверьте параметры запроса";
        switch (error) {
            case ApiError expected -> {
                status = expected.status().value();
                message = expected.getMessage();
            }
            case MethodArgumentNotValidException invalid -> {
                if (invalid.getBindingResult().getFieldError() != null) {
                    var field = invalid.getBindingResult().getFieldError();
                    message = field.getField() + ": " + field.getDefaultMessage();
                }
            }
            case OptimisticLockingFailureException ignored -> {
                status = 409;
                message = "Запись уже изменена. Обновите её перед повторной попыткой";
            }
            case DataIntegrityViolationException ignored -> {
                status = 409;
                message = "Запись конфликтует с существующими данными или связями";
            }
            case AccessDeniedException ignored -> {
                status = 403;
                message = "Недостаточно прав";
            }
            case ErrorResponse standard -> {
                status = standard.getStatusCode().value();
                if (status == 404) message = "Ресурс не найден";
            }
            case org.springframework.http.converter.HttpMessageNotReadableException ignored -> {}
            default -> {
                status = 500;
                message = "Внутренняя ошибка сервера";
                org.slf4j.LoggerFactory.getLogger(ApiErrors.class)
                        .error("Request failed: {}", request.getAttribute("correlationId"), error);
            }
        }
        return ResponseEntity.status(status).body(body(status, message, request));
    }
}
