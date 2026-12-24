package com.educationplatform.service;


import static com.educationplatform.entity.TaskLanguage.SQL;
import static com.educationplatform.dto.TrainerDtos.Verdict.ACCEPTED;
import static com.educationplatform.dto.TrainerDtos.Verdict.INCORRECT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.educationplatform.entity.Course;
import com.educationplatform.entity.Lesson;
import com.educationplatform.entity.Task;
import com.educationplatform.entity.TaskLanguage;
import com.educationplatform.service.ContentService.PublishedTask;
import com.educationplatform.entity.User;
import com.educationplatform.repository.UserRepository;
import com.educationplatform.exception.ApiError;
import com.educationplatform.exception.ApiException;
import com.educationplatform.entity.Attempt;
import com.educationplatform.repository.AttemptRepository;
import com.educationplatform.entity.Progress;
import com.educationplatform.repository.ProgressRepository;
import com.educationplatform.repository.ProgressRepository.CourseProgressRow;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;

@ExtendWith(MockitoExtension.class)
class TrainerServiceTest {
    private static final String KEY = "12345678-abcd-1234-abcd-123456789abc";
    private static final Instant TIME = Instant.parse("2026-01-02T03:04:05.123456Z");

    @Mock private UserRepository users;
    @Mock private ContentService content;
    @Mock private AttemptRepository attempts;
    @Mock private ProgressRepository progress;
    @Mock private EntityManager entities;
    @Mock private User user;
    @Mock private Task task;
    @Mock private Course course;
    private TrainerService trainer;

    @BeforeEach
    void setUp() {
        trainer = new TrainerService(users, content, attempts, progress, entities);
    }

    @ParameterizedTest
    @CsvSource({"SQL, SELECT 1", "JAVA, return 1;"})
    void locksBeforeReplayLookupAndPersistsRawTextBeforeRecalculatingProgress(TaskLanguage language, String solution) {
        String raw = " \r\n" + solution + "\r\n ";
        when(task.getId()).thenReturn(7L);
        when(users.findByIdForUpdate(2L)).thenReturn(Optional.of(user));
        when(attempts.findByUserIdAndIdempotencyKey(2, KEY)).thenReturn(Optional.empty());
        when(content.publishedTask(7)).thenReturn(new PublishedTask(7L, 8L, 9L, language, solution));
        when(entities.getReference(Task.class, 7L)).thenReturn(task);
        when(entities.getReference(Course.class, 9L)).thenReturn(course);
        when(attempts.saveAndFlush(any())).thenAnswer(call -> {
            Attempt attempt = call.getArgument(0);
            assertThat(attempt.getSubmittedCode()).isEqualTo(raw);
            assertThat(attempt.getIdempotencyKey()).isEqualTo(KEY);
            assertThat(attempt.getSubmittedAt().getNano() % 1000).isZero();
            ReflectionTestUtils.setField(attempt, "id", 1L);
            return attempt;
        });
        var counts = computedRow(1);
        when(progress.courseProgress(2, 9)).thenReturn(List.of(counts));
        when(progress.findByUserIdAndCourseId(2, 9)).thenReturn(Optional.empty());

        assertThat(trainer.submit(2, 7, raw, KEY.toUpperCase(java.util.Locale.ROOT)).verdict())
                .isEqualTo(ACCEPTED);
        var order = inOrder(users, attempts, content, progress);
        order.verify(users).findByIdForUpdate(2L);
        order.verify(attempts).findByUserIdAndIdempotencyKey(2, KEY);
        order.verify(content).publishedTask(7);
        order.verify(attempts).saveAndFlush(any());
        order.verify(progress).courseProgress(2, 9);
        order.verify(progress).findByUserIdAndCourseId(2, 9);
        order.verify(progress).saveAndFlush(org.mockito.ArgumentMatchers.argThat(
                result -> result.getCompletedLessons() == 1));
    }

    @Test
    void replaysExactOriginalAndRejectsChangedTaskOrRawTextWithoutWrites() {
        when(users.findByIdForUpdate(2L)).thenReturn(Optional.of(user));
        when(task.getId()).thenReturn(7L);
        var previous = new Attempt(user, task, "SELECT 1", true, TIME, KEY);
        ReflectionTestUtils.setField(previous, "id", 12L);
        when(attempts.findByUserIdAndIdempotencyKey(2, KEY)).thenReturn(Optional.of(previous));
        var original = trainer.submit(2, 7, "SELECT 1", KEY);
        assertThat(original.id()).isEqualTo(12);
        assertThat(original.submittedAt()).isEqualTo(TIME);
        assertThat(original.verdict()).isEqualTo(ACCEPTED);
        assertThat(trainer.submit(2, 7, "SELECT 1", KEY)).isEqualTo(original);
        assertApiError(() -> trainer.submit(2, 7, " SELECT 1 ", KEY), HttpStatus.CONFLICT);
        assertApiError(() -> trainer.submit(2, 8, "SELECT 1", KEY), HttpStatus.CONFLICT);
        verify(attempts, never()).saveAndFlush(any());
        verifyNoInteractions(content, progress, entities);
    }

    @Test
    void noKeyCreatesEachAttemptAndUpdatesExistingProgressWithAbsoluteCount() {
        when(users.findByIdForUpdate(2L)).thenReturn(Optional.of(user));
        when(content.publishedTask(7)).thenReturn(new PublishedTask(7L, 8L, 9L, SQL, "SELECT 1"));
        when(entities.getReference(Task.class, 7L)).thenReturn(task);
        when(attempts.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        var counts = computedRow(1);
        when(progress.courseProgress(2, 9)).thenReturn(List.of(counts));
        var summary = new Progress(user, course, 0);
        when(progress.findByUserIdAndCourseId(2, 9)).thenReturn(Optional.of(summary));

        assertThat(trainer.submit(2, 7, "SELECT 2", null).verdict()).isEqualTo(INCORRECT);
        assertThat(trainer.submit(2, 7, "SELECT 2", null).feedback()).doesNotContain("SELECT");
        verify(attempts, org.mockito.Mockito.times(2)).saveAndFlush(any());
        verify(attempts, never()).findByUserIdAndIdempotencyKey(org.mockito.ArgumentMatchers.anyLong(), any());
        assertThat(summary.getCompletedLessons()).isEqualTo(1);
    }

    @Test
    void rejectsBlankCodeOrMalformedKeyBeforeAccessingPersistence() {
        assertApiError(() -> trainer.submit(2, 7, " \n ", null), HttpStatus.BAD_REQUEST);
        assertApiError(() -> trainer.submit(2, 7, "SELECT 1", "1-1-1-1-1"), HttpStatus.BAD_REQUEST);
        verifyNoInteractions(users, attempts, content, progress, entities);
    }

    @Test
    void hiddenOrMissingTaskNeverWritesAnAttempt() {
        when(users.findByIdForUpdate(2L)).thenReturn(Optional.of(user));
        when(content.publishedTask(7)).thenThrow(new ApiException(
                new ApiError(HttpStatus.NOT_FOUND, "CONTENT_NOT_FOUND", "Материал не найден.")));
        assertApiError(() -> trainer.submit(2, 7, "SELECT 1", null), HttpStatus.NOT_FOUND);
        verifyNoInteractions(attempts, progress, entities);
    }

    @Test
    void historyScopesBothQueriesByUserAndUsesDescendingTimeAndId() {
        when(task.getId()).thenReturn(7L);
        var lesson = mock(Lesson.class);
        when(task.getLesson()).thenReturn(lesson);
        when(lesson.getCourse()).thenReturn(course);
        when(lesson.getId()).thenReturn(8L);
        when(course.getId()).thenReturn(9L);
        var request = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "submittedAt", "id"));
        var previous = new Attempt(user, task, " original ", false, TIME, null);
        ReflectionTestUtils.setField(previous, "id", 12L);
        var page = new PageImpl<>(List.of(previous), request, 6);
        when(attempts.findByUserIdAndTaskId(2, 7, request)).thenReturn(page);
        when(attempts.findByUserId(3, request)).thenReturn(Page.empty(request));
        var history = trainer.history(2, 7L, 1, 5);
        assertThat(history.totalElements()).isEqualTo(6);
        assertThat(history.items()).singleElement().satisfies(item -> {
            assertThat(item.courseId()).isEqualTo(9L);
            assertThat(item.lessonId()).isEqualTo(8L);
            assertThat(item.submittedCode()).isEqualTo(" original ");
            assertThat(item.verdict()).isEqualTo(INCORRECT);
        });
        assertThat(trainer.history(3, null, 1, 5).items()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"0,20,0", "1,20,20", "21474836,100,2147483600", "2147483647,1,2147483647"})
    void acceptsHistoryOffsetWithinJpaRange(int page, int size, long offset) {
        var request = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "submittedAt", "id"));
        assertThat(request.getOffset()).isEqualTo(offset);
        when(attempts.findByUserId(2, request)).thenReturn(Page.empty(request));

        assertThat(trainer.history(2, null, page, size).items()).isEmpty();
        verify(attempts).findByUserId(2, request);
    }

    @ParameterizedTest
    @CsvSource({"1073741824,2", "21474837,100", "2147483647,100"})
    void rejectsHistoryOffsetAboveJpaRangeBeforeEitherRepositoryQuery(int page, int size) {
        assertThatThrownBy(() -> trainer.history(2, null, page, size))
                .isInstanceOfSatisfying(ApiException.class, failure -> {
                    assertThat(failure.error().status()).isEqualTo(400);
                    assertThat(failure.error().code()).isEqualTo("INVALID_PAGE_OFFSET");
                });
        assertApiError(() -> trainer.history(2, 7L, page, size), HttpStatus.BAD_REQUEST);
        verifyNoInteractions(attempts);
    }

    @Test
    void progressFormatsSnapshotAndRejectsHiddenCoursesOrInconsistentSummary() {
        var first = computedRow(1);
        when(first.getTotalLessons()).thenReturn(3);
        when(first.getStoredLessons()).thenReturn(1);
        when(first.getCourseId()).thenReturn(9L);
        when(first.getLessonId()).thenReturn(8L);
        when(first.getCompleted()).thenReturn(true);
        var second = mock(CourseProgressRow.class);
        when(second.getLessonId()).thenReturn(10L);
        var third = mock(CourseProgressRow.class);
        when(third.getLessonId()).thenReturn(11L);
        when(progress.courseProgress(2, 9)).thenReturn(List.of(first, second, third));
        when(progress.courseProgress(2, 10)).thenReturn(List.of());
        var inconsistent = computedRow(1);
        when(progress.courseProgress(2, 11)).thenReturn(List.of(inconsistent));
        assertThat(trainer.courseProgress(2, 9).percent()).isEqualTo(33);
        assertThat(trainer.courseProgress(2, 9).lessons())
                .extracting(lesson -> lesson.completed()).containsExactly(true, false, false);
        assertApiError(() -> trainer.courseProgress(2, 10), HttpStatus.NOT_FOUND);
        assertApiError(() -> trainer.courseProgress(2, 11), HttpStatus.INTERNAL_SERVER_ERROR);
        verify(progress, never()).saveAndFlush(any());
    }

    @Test
    void declaresReadCommittedAndRollsBackOnDataIntegrityErrors() throws Exception {
        var attributes = new AnnotationTransactionAttributeSource().getTransactionAttribute(
                TrainerService.class.getMethod("submit", long.class, long.class, String.class, String.class),
                TrainerService.class);
        assertThat(attributes).isNotNull();
        assertThat(attributes.isReadOnly()).isFalse();
        assertThat(attributes.getIsolationLevel()).isEqualTo(TransactionDefinition.ISOLATION_READ_COMMITTED);
        assertThat(attributes.rollbackOn(new DataIntegrityViolationException("fixture"))).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"0,0,0", "2,0,0", "2,1,50", "2,2,100"})
    void convertsAbsoluteProgressCountsToPercent(int total, int completed, int expectedPercent) {
        var counts = computedRow(completed);
        when(counts.getStoredLessons()).thenReturn(completed);
        when(counts.getTotalLessons()).thenReturn(total);
        when(progress.courseProgress(2, 9)).thenReturn(List.of(counts));
        assertThat(trainer.courseProgress(2, 9).percent()).isEqualTo(expectedPercent);
    }

    @Test
    void propagatesFailedProgressFlushInsteadOfReturningAnAttemptResult() {
        when(users.findByIdForUpdate(2L)).thenReturn(Optional.of(user));
        when(content.publishedTask(7)).thenReturn(new PublishedTask(7L, 8L, 9L, SQL, "SELECT 1"));
        when(entities.getReference(Task.class, 7L)).thenReturn(task);
        when(attempts.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        var counts = computedRow(1);
        when(progress.courseProgress(2, 9)).thenReturn(List.of(counts));
        when(progress.findByUserIdAndCourseId(2, 9)).thenReturn(Optional.of(new Progress(user, course, 0)));
        var failure = new DataIntegrityViolationException("fixture");
        when(progress.saveAndFlush(any())).thenThrow(failure);
        assertThatThrownBy(() -> trainer.submit(2, 7, "SELECT 1", null)).isSameAs(failure);
    }

    private static CourseProgressRow computedRow(int count) {
        var row = mock(CourseProgressRow.class);
        when(row.getComputedLessons()).thenReturn(count);
        return row;
    }

    private static void assertApiError(Runnable action, HttpStatus status) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(ApiException.class,
                error -> assertThat(error.error().status()).isEqualTo(status.value()));
    }
}
