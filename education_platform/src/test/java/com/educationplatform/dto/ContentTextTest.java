package com.educationplatform.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.function.Function;
import java.util.stream.Stream;

import com.educationplatform.dto.ContentDtos.CourseRequest;
import com.educationplatform.dto.ContentDtos.LessonRequest;
import com.educationplatform.dto.ContentDtos.TaskRequest;
import com.educationplatform.entity.TaskDifficulty;
import com.educationplatform.entity.TaskLanguage;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ContentTextTest {

    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();
    private static final String SUPPLEMENTARY = "😀";

    @AfterAll
    static void closeValidatorFactory() {
        VALIDATORS.close();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fields")
    void validatesContentField(TextField field) {
        String ascii = "a".repeat(field.max());
        String mixed = "а".repeat(field.max() - 3) + SUPPLEMENTARY + "𝄞𐍈";
        assertThat(mixed.length()).isGreaterThan(field.max());
        assertAll(field.label(),
                () -> field.accepts(ascii),
                () -> field.rejects(ascii + "a"),
                () -> field.accepts(mixed),
                () -> field.rejects(mixed + SUPPLEMENTARY),
                () -> field.rejects("\0текст", "NUL"),
                () -> field.rejects("те\0кст", "NUL"),
                () -> field.rejects("текст\0", "NUL"),
                () -> field.rejects("текст" + (char) 0xD800, "Unicode"),
                () -> field.rejects((char) 0xDC00 + "текст", "Unicode"),
                () -> field.rejects(null),
                () -> field.checkBlank(""),
                () -> field.checkBlank(" \t\r\n "));
    }

    private static Stream<TextField> fields() {
        return Stream.of(
                new TextField("course title", "title", 160, true, value -> new CourseRequest(value, "Описание")),
                new TextField("course description", "description", 2000, true,
                        value -> new CourseRequest("Название", value)),
                new TextField("lesson title", "title", 160, true, value -> new LessonRequest(value, 1, "Теория")),
                new TextField("lesson theory", "theoryText", 20000, false, value -> new LessonRequest("Урок", 1, value)),
                new TextField("task description", "description", 4000, true, value -> task(value, "SELECT 1")),
                new TextField("task reference", "referenceAnswer", 10000, false, value -> task("Условие", value)));
    }

    private static TaskRequest task(String description, String reference) {
        return new TaskRequest(1, TaskLanguage.SQL, description, TaskDifficulty.EASY, reference);
    }

    private record TextField(String label, String property, int max, boolean mustNotBeBlank,
                             Function<String, Object> request) {
        void accepts(String value) {
            assertThat(VALIDATORS.getValidator().validate(request.apply(value))).isEmpty();
        }

        void rejects(String value) {
            rejects(value, null);
        }

        void rejects(String value, String message) {
            assertThat(VALIDATORS.getValidator().validate(request.apply(value)))
                    .singleElement().satisfies(violation -> {
                        assertThat(violation.getPropertyPath().toString()).isEqualTo(property);
                        if (message != null) {
                            assertThat(violation.getMessage()).contains(message);
                        }
                    });
        }

        void checkBlank(String value) {
            if (mustNotBeBlank) {
                rejects(value);
            } else {
                accepts(value);
            }
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
