package com.educationplatform.service;


import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import com.educationplatform.entity.Course;
import com.educationplatform.entity.Task;
import com.educationplatform.service.ContentService.PublishedTask;
import com.educationplatform.entity.User;
import com.educationplatform.repository.UserRepository;
import com.educationplatform.exception.ApiError;
import com.educationplatform.exception.ApiException;
import com.educationplatform.exception.ApiPageRequest;
import com.educationplatform.dto.TrainerDtos.CourseProgress;
import com.educationplatform.dto.TrainerDtos.HistoryItem;
import com.educationplatform.dto.TrainerDtos.HistoryPage;
import com.educationplatform.dto.TrainerDtos.LessonProgress;
import com.educationplatform.dto.TrainerDtos.SubmissionResult;
import com.educationplatform.dto.TrainerDtos.Verdict;
import com.educationplatform.entity.Attempt;
import com.educationplatform.repository.AttemptRepository;
import com.educationplatform.entity.Progress;
import com.educationplatform.repository.ProgressRepository;
import com.educationplatform.repository.ProgressRepository.CourseProgressRow;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TrainerService {
    private static final Pattern UUID_TEXT = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", Pattern.CASE_INSENSITIVE);
    private static final Sort HISTORY_ORDER = Sort.by(Sort.Direction.DESC, "submittedAt", "id");

    private final UserRepository users;
    private final ContentService content;
    private final AttemptRepository attempts;
    private final ProgressRepository progress;
    private final EntityManager entities;

    public TrainerService(UserRepository users, ContentService content, AttemptRepository attempts,
                          ProgressRepository progress, EntityManager entities) {
        this.users = users;
        this.content = content;
        this.attempts = attempts;
        this.progress = progress;
        this.entities = entities;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SubmissionResult submit(long userId, long taskId, String submittedCode, String idempotencyKey) {
        String normalized = SolutionChecker.normalizeSubmission(submittedCode);
        String key = canonicalKey(idempotencyKey);
        User user = users.findByIdForUpdate(userId).orElseThrow(() -> new ApiException(new ApiError(
                HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Учётная запись не найдена.")));
        if (key != null) {
            Attempt previous = attempts.findByUserIdAndIdempotencyKey(userId, key).orElse(null);
            if (previous != null) {
                if (previous.getTask().getId() != taskId || !previous.getSubmittedCode().equals(submittedCode)) {
                    throw new ApiException(new ApiError(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT",
                            "Этот ключ уже использован для другой задачи или другого исходного текста."));
                }
                return submissionResult(previous);
            }
        }

        PublishedTask published = content.publishedTask(taskId);
        boolean correct = SolutionChecker.matches(normalized, published.referenceAnswer());
        // Store the database precision so a replay returns the same timestamp as the first response.
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        Attempt attempt = attempts.saveAndFlush(new Attempt(user, entities.getReference(Task.class, published.id()),
                submittedCode, correct, now, key));
        long courseId = published.courseId();
        int completed = courseRows(userId, courseId).getFirst().getComputedLessons();
        Progress summary = progress.findByUserIdAndCourseId(userId, courseId).orElseGet(
                () -> new Progress(user, entities.getReference(Course.class, courseId), completed));
        summary.recordCompletedLessons(completed);
        progress.saveAndFlush(summary);
        return submissionResult(attempt);
    }

    public HistoryPage history(long userId, Long taskId, int page, int size) {
        PageRequest request = ApiPageRequest.of(page, size, HISTORY_ORDER);
        Page<Attempt> result = taskId == null
                ? attempts.findByUserId(userId, request) : attempts.findByUserIdAndTaskId(userId, taskId, request);
        List<HistoryItem> items = result.stream().map(attempt -> {
            Task task = attempt.getTask();
            var lesson = task.getLesson();
            return new HistoryItem(attempt.getId(), task.getId(), lesson.getCourse().getId(), lesson.getId(),
                    verdict(attempt), attempt.getSubmittedAt(), attempt.getSubmittedCode());
        }).toList();
        return new HistoryPage(items, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    public CourseProgress courseProgress(long userId, long courseId) {
        List<CourseProgressRow> rows = courseRows(userId, courseId);
        CourseProgressRow first = rows.getFirst();
        int total = first.getTotalLessons();
        int completed = first.getStoredLessons();
        if (completed != first.getComputedLessons()) {
            throw new ApiException(new ApiError(HttpStatus.INTERNAL_SERVER_ERROR, "INCONSISTENT_PROGRESS",
                    "Не удалось получить согласованный прогресс курса."));
        }
        int percent = total == 0 ? 0 : (int) (100L * completed / total);
        List<LessonProgress> lessons = rows.stream().filter(row -> row.getLessonId() != null)
                .map(row -> new LessonProgress(row.getLessonId(), row.getCompleted())).toList();
        return new CourseProgress(first.getCourseId(), total, completed, percent, lessons);
    }

    private List<CourseProgressRow> courseRows(long userId, long courseId) {
        List<CourseProgressRow> rows = progress.courseProgress(userId, courseId);
        if (rows.isEmpty()) {
            throw new ApiException(new ApiError(HttpStatus.NOT_FOUND, "CONTENT_NOT_FOUND", "Материал не найден."));
        }
        return rows;
    }

    private static String canonicalKey(String value) {
        if (value == null) {
            return null;
        }
        if (!UUID_TEXT.matcher(value).matches()) {
            throw new ApiException(new ApiError(HttpStatus.BAD_REQUEST, "INVALID_IDEMPOTENCY_KEY",
                    "Idempotency-Key должен быть UUID."));
        }
        return UUID.fromString(value).toString();
    }

    private static SubmissionResult submissionResult(Attempt attempt) {
        Verdict verdict = verdict(attempt);
        String feedback = verdict == Verdict.ACCEPTED ? "Решение совпало с эталоном."
                : "Решение отличается от эталонного текста.";
        return new SubmissionResult(attempt.getId(), attempt.getTask().getId(), verdict,
                attempt.getSubmittedAt(), feedback);
    }

    private static Verdict verdict(Attempt attempt) {
        return attempt.isCorrect() ? Verdict.ACCEPTED : Verdict.INCORRECT;
    }
}
