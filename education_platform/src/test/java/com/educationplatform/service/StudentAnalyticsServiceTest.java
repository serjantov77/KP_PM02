package com.educationplatform.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import com.educationplatform.repository.StudentAnalyticsRepository.Activity;
import com.educationplatform.exception.ApiException;
import com.educationplatform.repository.StudentAnalyticsRepository;
import com.educationplatform.repository.StudentAnalyticsRepository.*;
import org.junit.jupiter.api.Test;

class StudentAnalyticsServiceTest {
    private final StudentAnalyticsRepository repository = mock(StudentAnalyticsRepository.class);
    private final StudentAnalyticsService service = new StudentAnalyticsService(repository);

    @Test
    void emptyStudentPagePreservesSummary() {
        when(repository.students(24, 12, null, null, Activity.ALL)).thenReturn(List.of(new StudentRow(3, 1, 2, false, 3, null, null, null, 0, 0, 0)));
        var page = service.students(2, 12, null, null, Activity.ALL);
        assertThat(page.items()).isEmpty();
        assertThat(page.summary().courseCompletions()).isEqualTo(2);
    }

    @Test
    void distinguishesEmptyCatalogAndUnknownStudent() {
        when(repository.courses(2, 0, 10)).thenReturn(List.of(
                new CourseRow(0, false, null, null, 0, 0, 0, 0, 0, 0)));
        assertThat(service.courses(2, 0, 10).items()).isEmpty();
        assertThatThrownBy(() -> service.courses(3, 0, 10)).isInstanceOf(ApiException.class);
    }

    @Test
    void floorsPercentagesAndHandlesEmptyCourse() {
        when(repository.courses(2, 0, 10)).thenReturn(List.of(
                new CourseRow(2, false, 1L, "SQL", 2, 1, 2, 3, 1, 2),
                new CourseRow(2, false, 2L, "Java", 0, 0, 0, 0, 0, 0)));
        var rows = service.courses(2, 0, 10).items();
        assertThat(rows.getFirst().taskPercent()).isEqualTo(66);
        assertThat(rows.getFirst().lessonPercent()).isEqualTo(50);
        assertThat(rows.getLast().taskPercent()).isNull();
        assertThat(rows.getLast().lessonPercent()).isZero();
    }

    @Test
    void refusesInconsistentProgressAndExcessiveOffset() {
        when(repository.students(0, 1, null, null, Activity.ALL)).thenReturn(List.of(new StudentRow(1, 1, 0, true, 1, 1L, "alice", "Иван Иванов", 1, 0, 0)));
        when(repository.courses(1, 0, 1)).thenReturn(List.of(
                new CourseRow(1, true, 1L, "SQL", 1, 0, 1, 1, 1, 1)));
        assertThatThrownBy(() -> service.students(0, 1, null, null, Activity.ALL)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.courses(1, 0, 1)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.students(Integer.MAX_VALUE, 100, null, null, Activity.ALL)).isInstanceOf(ApiException.class);
    }
}
