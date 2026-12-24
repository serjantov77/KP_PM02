package com.educationplatform.dto;

import java.util.List;

public final class AnalyticsDtos {
    private AnalyticsDtos() {}

    public record Summary(long studentsTotal, long studentsWithAttempts, long courseCompletions) {}
    public record StudentResult(long studentId, String login, String fullName, long correctAttempts, long incorrectAttempts, long completedCourses) {}
    public record StudentResults(Summary summary, List<StudentResult> items, int page, int size, long totalElements) {}
    public record CourseResult(long courseId, String title, long correctAttempts, long incorrectAttempts,
                               long solvedTasks, long totalTasks, Integer taskPercent,
                               long completedLessons, long totalLessons, int lessonPercent) {}
    public record CourseResults(long studentId, List<CourseResult> items, int page, int size, long totalElements) {}
}
