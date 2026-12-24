package com.educationplatform.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import com.educationplatform.exception.ApiError;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

@Component
class SecurityErrors {

    private final ObjectMapper objectMapper;

    SecurityErrors(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    void unauthorized(HttpServletRequest request, HttpServletResponse response,
                      AuthenticationException exception) throws IOException {
        if (!"XMLHttpRequest".equals(request.getHeader("X-Requested-With"))) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"education-platform\", charset=\"UTF-8\"");
        }
        write(response, new ApiError(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED",
                "Требуются действительные учётные данные."));
    }

    void forbidden(HttpServletRequest request, HttpServletResponse response,
                   AccessDeniedException exception) throws IOException {
        if (exception instanceof CsrfException) {
            write(response, new ApiError(HttpStatus.FORBIDDEN, "INVALID_CSRF_TOKEN",
                    "Требуется действительный CSRF-токен."));
            return;
        }
        write(response, new ApiError(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Недостаточно прав."));
    }

    private void write(HttpServletResponse response, ApiError error) throws IOException {
        response.setStatus(error.status());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), error);
    }
}
