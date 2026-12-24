package com.educationplatform.dto;

import java.io.IOException;
import java.util.List;

import com.educationplatform.entity.CourseStatus;
import com.educationplatform.entity.TaskDifficulty;
import com.educationplatform.entity.TaskLanguage;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.data.domain.Page;

public final class ContentDtos {

    private static final int TITLE_LIMIT = 160;
    private static final int COURSE_DESCRIPTION_LIMIT = 2000;
    private static final int THEORY_LIMIT = 20000;
    private static final int TASK_DESCRIPTION_LIMIT = 4000;
    private static final int REFERENCE_LIMIT = 10000;

    private ContentDtos() {
    }

    public record CourseRequest(
            @JsonDeserialize(using = TextDeserializer.class) @NotBlank
            @ContentText(max = TITLE_LIMIT) @Schema(maxLength = TITLE_LIMIT) String title,
            @JsonDeserialize(using = TextDeserializer.class) @NotBlank
            @ContentText(max = COURSE_DESCRIPTION_LIMIT) @Schema(maxLength = COURSE_DESCRIPTION_LIMIT) String description) {
    }

    public record LessonRequest(
            @JsonDeserialize(using = TextDeserializer.class) @NotBlank
            @ContentText(max = TITLE_LIMIT) @Schema(maxLength = TITLE_LIMIT) String title,
            @JsonDeserialize(using = OrderNumberDeserializer.class) @NotNull @Positive Integer orderNum,
            @JsonDeserialize(using = TextDeserializer.class) @NotNull
            @ContentText(max = THEORY_LIMIT) @Schema(maxLength = THEORY_LIMIT) String theoryText) {
    }

    public record TaskRequest(
            @JsonDeserialize(using = OrderNumberDeserializer.class) @NotNull @Positive Integer orderNum,
            @NotNull TaskLanguage language,
            @JsonDeserialize(using = TextDeserializer.class) @NotBlank
            @ContentText(max = TASK_DESCRIPTION_LIMIT) @Schema(maxLength = TASK_DESCRIPTION_LIMIT) String description,
            @NotNull TaskDifficulty difficulty,
            @JsonDeserialize(using = TextDeserializer.class) @NotNull
            @ContentText(max = REFERENCE_LIMIT) @Schema(maxLength = REFERENCE_LIMIT) String referenceAnswer) {
    }

    public record PageResponse<T>(List<T> items, int page, int size, long totalElements) {
        public static <T> PageResponse<T> from(Page<T> result) {
            return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                    result.getTotalElements());
        }
    }

    public record AdminCourse(Long id, String title, String description, CourseStatus status) {
    }

    public record AdminLesson(Long id, Long courseId, String title, int orderNum, String theoryText) {
    }

    public record AdminTask(Long id, Long lessonId, int orderNum, TaskLanguage language,
                            String description, TaskDifficulty difficulty, String referenceAnswer) {
    }

    public record StudentCourse(Long id, String title, String description) {
    }

    public record StudentCourseDetails(Long id, String title, String description, List<LessonSummary> lessons) {
    }

    public record LessonSummary(Long id, String title, int orderNum) {
    }

    public record StudentLesson(Long id, Long courseId, String title, int orderNum, String theoryText,
                                List<StudentTask> tasks) {
    }

    public record StudentTask(Long id, Long lessonId, int orderNum, TaskLanguage language,
                              String description, TaskDifficulty difficulty) {
    }

    static final class OrderNumberDeserializer extends StdDeserializer<Integer> {

        OrderNumberDeserializer() {
            super(Integer.class);
        }

        @Override
        public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
                return (Integer) context.handleUnexpectedToken(Integer.class, parser);
            }
            return parser.getIntValue();
        }
    }

    static final class TextDeserializer extends StdDeserializer<String> {

        TextDeserializer() {
            super(String.class);
        }

        @Override
        public String deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (!parser.hasToken(JsonToken.VALUE_STRING)) {
                return (String) context.handleUnexpectedToken(String.class, parser);
            }
            return parser.getText();
        }
    }
}
