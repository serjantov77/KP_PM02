package com.educationplatform.dto;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public final class TrainerDtos {
    private TrainerDtos() {
    }

    public record Submission(
            @NotNull @ContentText(max = 10000) @Schema(maxLength = 10000) String submittedCode) {
        @JsonCreator
        public static Submission fromJson(@JsonProperty("submittedCode") JsonNode code) {
            if (code == null || code.isNull()) {
                return new Submission(null);
            }
            if (!code.isTextual()) {
                throw new IllegalArgumentException("Expected submittedCode to be text.");
            }
            String text = code.textValue();
            if (text.codePoints().anyMatch(point -> point >= Character.MIN_SURROGATE
                    && point <= Character.MAX_SURROGATE)) {
                throw new IllegalArgumentException("Expected valid Unicode in submittedCode.");
            }
            return new Submission(text);
        }

        @Override
        public String toString() {
            return "Submission[redacted]";
        }
    }

    public enum Verdict {
        ACCEPTED, INCORRECT
    }

    public record SubmissionResult(Long id, Long taskId, Verdict verdict, Instant submittedAt, String feedback) {
    }

    public record HistoryItem(Long id, Long taskId, Long courseId, Long lessonId,
                              Verdict verdict, Instant submittedAt, String submittedCode) {
        @Override
        public String toString() {
            return "HistoryItem[id=" + id + ", taskId=" + taskId + ", verdict=" + verdict
                    + ", submittedAt=" + submittedAt + "]";
        }
    }

    public record HistoryPage(List<HistoryItem> items, int page, int size, long totalElements) {
    }

    public record CourseProgress(Long courseId, int totalLessons, int completedLessons, int percent,
                                 List<LessonProgress> lessons) {
    }

    public record LessonProgress(Long lessonId, boolean completed) {
    }
}
