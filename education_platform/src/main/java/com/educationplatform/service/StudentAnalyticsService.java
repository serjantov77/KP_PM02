package com.educationplatform.service;


import com.educationplatform.exception.ApiError;
import com.educationplatform.exception.ApiException;
import com.educationplatform.exception.ApiPageRequest;
import com.educationplatform.dto.AnalyticsDtos.*;
import com.educationplatform.repository.StudentAnalyticsRepository;
import com.educationplatform.repository.StudentAnalyticsRepository.Activity;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StudentAnalyticsService {
    private final StudentAnalyticsRepository repository;

    public StudentAnalyticsService(StudentAnalyticsRepository repository) {
        this.repository = repository;
    }

    public StudentResults students(int page, int size, Long studentId, String search, Activity activity) {
        var rows = repository.students(offset(page, size), size, studentId, search, activity);
        var first = rows.getFirst();
        checkProgress(first.mismatch());
        var summary = new Summary(first.total(), first.started(), first.completions());
        var items = rows.stream().filter(r -> r.studentId() != null)
                .map(r -> new StudentResult(r.studentId(), r.login(), r.fullName(), r.correct(), r.incorrect(), r.finished())).toList();
        return new StudentResults(summary, items, page, size, first.matched());
    }

    public CourseResults courses(long studentId, int page, int size) {
        var rows = repository.courses(studentId, offset(page, size), size);
        if (rows.isEmpty()) {
            throw new ApiException(new ApiError(HttpStatus.NOT_FOUND, "STUDENT_NOT_FOUND", "Студент не найден."));
        }
        var first = rows.getFirst();
        checkProgress(first.mismatch());
        var items = rows.stream().filter(r -> r.courseId() != null)
                .map(r -> new CourseResult(r.courseId(), r.title(), r.correct(), r.incorrect(),
                        r.solved(), r.tasks(), r.tasks() == 0 ? null : percent(r.solved(), r.tasks()),
                        r.done(), r.lessons(), percent(r.done(), r.lessons()))).toList();
        return new CourseResults(studentId, items, page, size, first.total());
    }

    private static long offset(int page, int size) {
        return ApiPageRequest.of(page, size, Sort.by("id")).getOffset();
    }

    private static int percent(long value, long total) {
        return total == 0 ? 0 : (int) (100L * value / total);
    }

    private static void checkProgress(boolean mismatch) {
        if (mismatch) {
            throw new ApiException(new ApiError(HttpStatus.INTERNAL_SERVER_ERROR, "INCONSISTENT_PROGRESS",
                    "Не удалось получить согласованный прогресс курса."));
        }
    }
}
