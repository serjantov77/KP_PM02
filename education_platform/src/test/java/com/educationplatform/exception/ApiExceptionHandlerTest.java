package com.educationplatform.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataIntegrityViolationException;

class ApiExceptionHandlerTest {
    @ParameterizedTest
    @CsvSource({"23505,uq_lessons_course_order,409", "23505,uq_tasks_lesson_order,409",
            "23505,uq_users_login,500", "23514,uq_tasks_lesson_order,500", "23505,,500"})
    void usesStructuredPostgresFieldsEvenWhenHibernateIsMisleading(String state, String name, int expected) {
        String fields = "C" + state + "\0MОшибка целостности\0" + (name == null ? "" : "n" + name + "\0");
        var pg = new PSQLException(new ServerErrorMessage(fields));
        var hibernate = new ConstraintViolationException("constraint", pg, "uq_lessons_course_order");
        var response = new ApiExceptionHandler().handleIntegrityViolation(
                new DataIntegrityViolationException("write failed", hibernate));
        assertThat(response.getStatusCode().value()).isEqualTo(expected);
        assertThat(response.getBody().code()).isEqualTo(expected == 409 ? "ORDER_CONFLICT" : "INTERNAL_ERROR");
    }
}
