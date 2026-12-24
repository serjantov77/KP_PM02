package com.educationplatform.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.educationplatform.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

class SolutionCheckerTest {
    @Test
    void normalizesLineEndingsAndStripsOuterWhitespaceOnly() {
        assertThat(SolutionChecker.normalizeSubmission(" \r\n first\r\n  second\rthird \t"))
                .isEqualTo("first\n  second\nthird");
        assertThat(SolutionChecker.matches("SELECT 1", "\r\nSELECT 1\r")).isTrue();
        assertThat(SolutionChecker.matches("return 1;", "\nreturn 1;   ")).isTrue();
        assertThat(SolutionChecker.matches("return 1 + 0;", "return 1;")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"select 1", "SELECT  1", "SELECT 1;", "SELECT 1 -- comment"})
    void preservesMeaningfulTextDifferences(String submission) {
        assertThat(SolutionChecker.matches(submission, "SELECT 1")).isFalse();
    }

    @Test
    void rejectsBlankSubmissionAndFailsClosedOnBlankReference() {
        assertThatThrownBy(() -> SolutionChecker.normalizeSubmission(" \r\n\t"))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.error().status()).isEqualTo(HttpStatus.BAD_REQUEST.value()));
        assertThatThrownBy(() -> SolutionChecker.matches("SELECT 1", " \r\n\t"))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.error().status()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value()));
    }
}
