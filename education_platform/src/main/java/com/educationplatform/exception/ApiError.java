package com.educationplatform.exception;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.http.HttpStatus;

public record ApiError(int status, String code, String message,
                       @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, String> fieldErrors) {

    public ApiError(HttpStatus status, String code, String message) {
        this(status.value(), code, message, Map.of());
    }
}
