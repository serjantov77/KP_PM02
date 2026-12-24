package com.educationplatform.exception;

import java.util.LinkedHashMap;
import java.util.Map;

import org.hibernate.exception.ConstraintViolationException;
import org.postgresql.util.PSQLException;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(basePackages = "com.educationplatform.controller.api")
public class ApiExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> handleApiException(ApiException exception) {
        ApiError error = exception.error();
        return ResponseEntity.status(error.status()).body(error);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> handleUnreadableBody() {
        return ResponseEntity.badRequest()
                .body(new ApiError(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Требуется корректное тело JSON."));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> handleInvalidBody(MethodArgumentNotValidException exception) {
        Map<String, String> fields = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error -> addFieldError(fields, error));
        return validationError(fields);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<ApiError> handleInvalidParameters(HandlerMethodValidationException exception) {
        Map<String, String> fields = new LinkedHashMap<>();
        exception.getParameterValidationResults().forEach(result -> {
            if (result instanceof ParameterErrors errors) {
                errors.getFieldErrors().forEach(error -> addFieldError(fields, error));
            } else {
                fields.put(result.getMethodParameter().getParameterName(), "Значение вне допустимого диапазона.");
            }
        });
        return validationError(fields);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> handleInvalidParameterType(MethodArgumentTypeMismatchException exception) {
        return validationError(Map.of(exception.getName(), "Некорректный тип параметра."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleIntegrityViolation(DataIntegrityViolationException exception) {
        String name = null;
        for (Throwable cause = exception.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof PSQLException pg) {
                // Hibernate may miss the name when PostgreSQL localizes the error message.
                var error = pg.getServerErrorMessage();
                name = "23505".equals(pg.getSQLState()) && error != null ? error.getConstraint() : null;
                break;
            }
            if (cause instanceof ConstraintViolationException violation && "23505".equals(violation.getSQLState())) {
                name = violation.getConstraintName();
            }
        }
        if ("uq_lessons_course_order".equals(name) || "uq_tasks_lesson_order".equals(name)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(HttpStatus.CONFLICT,
                    "ORDER_CONFLICT", "Эта позиция уже занята в родительской коллекции."));
        }
        return internalError();
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleUnexpected(Exception exception) throws Exception {
        if (exception instanceof ErrorResponse || exception instanceof AuthenticationException
                || exception instanceof AccessDeniedException
                || AnnotatedElementUtils.hasAnnotation(exception.getClass(), ResponseStatus.class)) {
            // Let Spring MVC and Spring Security preserve their established statuses and headers.
            throw exception;
        }
        return internalError();
    }

    private static ResponseEntity<ApiError> internalError() {
        return ResponseEntity.internalServerError().body(new ApiError(HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_ERROR", "Произошла внутренняя ошибка."));
    }

    private static void addFieldError(Map<String, String> fields, FieldError error) {
        fields.putIfAbsent(error.getField(), error.getDefaultMessage());
    }

    private static ResponseEntity<ApiError> validationError(Map<String, String> fields) {
        return ResponseEntity.badRequest().body(new ApiError(400, "VALIDATION_FAILED",
                "Проверьте поля и параметры запроса.", fields));
    }
}
