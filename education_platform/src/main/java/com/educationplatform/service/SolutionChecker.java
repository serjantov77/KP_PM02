package com.educationplatform.service;

import com.educationplatform.exception.ApiError;
import com.educationplatform.exception.ApiException;
import org.springframework.http.HttpStatus;

final class SolutionChecker {
    private SolutionChecker() {
    }

    static String normalizeSubmission(String submittedCode) {
        String normalized = normalize(submittedCode);
        if (normalized.isEmpty()) {
            throw new ApiException(new ApiError(HttpStatus.BAD_REQUEST, "EMPTY_SUBMISSION",
                    "Введите непустое решение."));
        }
        return normalized;
    }

    static boolean matches(String normalizedSubmission, String reference) {
        String normalizedReference = reference == null ? "" : normalize(reference);
        if (normalizedReference.isEmpty()) {
            throw new ApiException(new ApiError(HttpStatus.INTERNAL_SERVER_ERROR, "INVALID_PUBLISHED_TASK",
                    "Проверка этой задачи недоступна."));
        }
        return normalizedSubmission.equals(normalizedReference);
    }

    private static String normalize(String text) {
        return text.replace("\r\n", "\n").replace('\r', '\n').strip();
    }
}
