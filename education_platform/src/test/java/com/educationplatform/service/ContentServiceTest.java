package com.educationplatform.service;


import static com.educationplatform.entity.CourseStatus.DRAFT;
import static com.educationplatform.entity.CourseStatus.PUBLISHED;
import static com.educationplatform.entity.TaskDifficulty.EASY;
import static com.educationplatform.entity.TaskLanguage.JAVA;
import static com.educationplatform.entity.TaskLanguage.SQL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import com.educationplatform.dto.ContentDtos.AdminLesson;
import com.educationplatform.dto.ContentDtos.AdminTask;
import com.educationplatform.dto.ContentDtos.CourseRequest;
import com.educationplatform.dto.ContentDtos.LessonRequest;
import com.educationplatform.dto.ContentDtos.TaskRequest;
import com.educationplatform.entity.Course;
import com.educationplatform.repository.CourseRepository;
import com.educationplatform.entity.Lesson;
import com.educationplatform.repository.LessonRepository;
import com.educationplatform.entity.Task;
import com.educationplatform.entity.TaskLanguage;
import com.educationplatform.repository.TaskRepository;
import com.educationplatform.exception.ApiException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;

@ExtendWith(MockitoExtension.class)
class ContentServiceTest {

    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();
    private static final CourseRequest COURSE_FIELDS = new CourseRequest("Основы SQL и Java", "Курс практики");
    private static final LessonRequest LESSON_FIELDS = new LessonRequest("Первый урок", 1, "Теория курса");
    private static final TaskRequest SQL_FIELDS = new TaskRequest(1, SQL, "Верните число", EASY, "SELECT 1");

    @Mock private CourseRepository courses;
    @Mock private LessonRepository lessons;
    @Mock private TaskRepository tasks;
    private ContentService service;
    private Course course;
    private Lesson lesson;
    private Task task;

    @BeforeEach
    void setUp() {
        service = new ContentService(courses, lessons, tasks, VALIDATORS.getValidator());
        course = identified(new Course("Курс", "Описание"), 10);
        lesson = identified(new Lesson(course, "Урок", 1, "Теория"), 20);
        task = identified(new Task(lesson, 1, SQL, "Описание задачи", EASY, "SELECT 1"), 30);
    }

    @AfterAll
    static void closeValidatorFactory() {
        VALIDATORS.close();
    }

    @Test
    void createsDraftAndUpdatesItUnderTheCourseLock() {
        when(courses.save(any(Course.class))).thenAnswer(call -> identified(call.getArgument(0), 11));
        assertThat(service.createCourse(COURSE_FIELDS).status()).isEqualTo(DRAFT);

        when(courses.findByIdForUpdate(10L)).thenReturn(Optional.of(course));
        assertThat(service.updateCourse(10, COURSE_FIELDS).title()).isEqualTo(COURSE_FIELDS.title());
        assertThat(course.getDescription()).isEqualTo(COURSE_FIELDS.description());
        verify(courses, never()).findById(10L);
    }

    @Test
    void readsAndPagesCoursesInIdOrderWithPublicationFilterForStudents() {
        PageRequest page = PageRequest.of(1, 2, Sort.by("id"));
        when(courses.findAll(page)).thenReturn(new PageImpl<>(List.of(course), page, 3));
        when(courses.findByStatus(PUBLISHED, page)).thenReturn(new PageImpl<>(List.of(), page, 2));
        when(courses.findById(10L)).thenReturn(Optional.of(course));

        assertThat(service.adminCourse(10).status()).isEqualTo(DRAFT);
        assertThat(service.adminCourses(1, 2).totalElements()).isEqualTo(3);
        assertThat(service.studentCourses(1, 2).items()).isEmpty();
        assertError(() -> service.adminCourse(99), 404, "CONTENT_NOT_FOUND");
    }

    @Test
    void rejectsOverflowingCourseOffsetsBeforeRepositoryAccess() {
        assertError(() -> service.adminCourses(1073741824, 2), 400, "INVALID_PAGE_OFFSET");
        assertError(() -> service.studentCourses(1073741824, 2), 400, "INVALID_PAGE_OFFSET");
        org.mockito.Mockito.verifyNoInteractions(courses);
    }

    @Test
    void createsAndUpdatesLessonOnlyAfterLockingTheParentCourse() {
        when(courses.findByIdForUpdate(10L)).thenReturn(Optional.of(course));
        when(lessons.saveAndFlush(any(Lesson.class))).thenAnswer(call -> identified(call.getArgument(0), 21));
        assertThat(service.createLesson(10, LESSON_FIELDS).courseId()).isEqualTo(10L);

        when(lessons.findCourseIdById(20L)).thenReturn(Optional.of(10L));
        when(lessons.findById(20L)).thenReturn(Optional.of(lesson));
        AdminLesson updated = service.updateLesson(20, new LessonRequest("Новое название", 2, "Новая теория"));
        assertThat(updated.orderNum()).isEqualTo(2);
        assertThat(updated.courseId()).isEqualTo(10L);
        InOrder order = inOrder(lessons, courses);
        order.verify(courses).findByIdForUpdate(10L);
        order.verify(lessons).saveAndFlush(any(Lesson.class));
        order.verify(lessons).findCourseIdById(20L);
        order.verify(courses).findByIdForUpdate(10L);
        order.verify(lessons).findById(20L);
        order.verify(lessons).flush();
    }

    @ParameterizedTest
    @EnumSource(TaskLanguage.class)
    void createsBothTaskLanguagesAfterLockingTheCourse(TaskLanguage language) {
        when(lessons.findCourseIdById(20L)).thenReturn(Optional.of(10L));
        when(courses.findByIdForUpdate(10L)).thenReturn(Optional.of(course));
        when(lessons.findById(20L)).thenReturn(Optional.of(lesson));
        when(tasks.saveAndFlush(any(Task.class))).thenAnswer(call -> identified(call.getArgument(0), 31));
        AdminTask result = service.createTask(20, new TaskRequest(1, language, "Описание", EASY, "Эталон"));
        assertThat(result.language()).isEqualTo(language);
        assertThat(result.referenceAnswer()).isEqualTo("Эталон");
        InOrder order = inOrder(lessons, courses, tasks);
        order.verify(lessons).findCourseIdById(20L);
        order.verify(courses).findByIdForUpdate(10L);
        order.verify(lessons).findById(20L);
        order.verify(tasks).saveAndFlush(any(Task.class));
    }

    @Test
    void updatesTaskWithoutChangingItsLessonAndReadsAdminReference() {
        when(tasks.findCourseIdById(30L)).thenReturn(Optional.of(10L));
        when(courses.findByIdForUpdate(10L)).thenReturn(Optional.of(course));
        when(tasks.findById(30L)).thenReturn(Optional.of(task));

        AdminTask result = service.updateTask(30, new TaskRequest(2, JAVA, "Новое условие", EASY, "return 2;"));
        assertThat(result.lessonId()).isEqualTo(20L);
        assertThat(result.orderNum()).isEqualTo(2);
        assertThat(service.adminTask(30).referenceAnswer()).isEqualTo("return 2;");
        InOrder order = inOrder(courses, tasks);
        order.verify(tasks).findCourseIdById(30L);
        order.verify(courses).findByIdForUpdate(10L);
        order.verify(tasks).findById(30L);
        order.verify(tasks).flush();
    }

    @Test
    void mapsAdminListsAndReadsInRepositoryOrder() {
        Lesson second = identified(new Lesson(course, "Следующий урок", 2, ""), 21);
        Task secondTask = identified(new Task(lesson, 2, JAVA, "Описание", EASY, ""), 31);
        when(courses.findById(10L)).thenReturn(Optional.of(course));
        when(lessons.findById(20L)).thenReturn(Optional.of(lesson));
        when(lessons.findByCourseIdOrderByOrderNum(10L)).thenReturn(List.of(lesson, second));
        when(tasks.findByLessonIdOrderByOrderNum(20L)).thenReturn(List.of(task, secondTask));
        assertThat(service.adminLessons(10)).extracting(AdminLesson::id).containsExactly(20L, 21L);
        assertThat(service.adminLesson(20).title()).isEqualTo(lesson.getTitle());
        assertThat(service.adminTasks(20)).extracting(AdminTask::id).containsExactly(30L, 31L);
    }

    @Test
    void rejectsEveryMutationWhenTheLockedCourseIsPublished() {
        course.publish();
        when(courses.findByIdForUpdate(10L)).thenReturn(Optional.of(course));
        when(lessons.findCourseIdById(20L)).thenReturn(Optional.of(10L));
        when(tasks.findCourseIdById(30L)).thenReturn(Optional.of(10L));
        assertError(() -> service.updateCourse(10, COURSE_FIELDS), 409, "COURSE_PUBLISHED");
        assertError(() -> service.createLesson(10, LESSON_FIELDS), 409, "COURSE_PUBLISHED");
        assertError(() -> service.updateLesson(20, LESSON_FIELDS), 409, "COURSE_PUBLISHED");
        assertError(() -> service.createTask(20, SQL_FIELDS), 409, "COURSE_PUBLISHED");
        assertError(() -> service.updateTask(30, SQL_FIELDS), 409, "COURSE_PUBLISHED");
        verify(lessons, never()).findById(any());
        verify(tasks, never()).findById(any());
        verify(lessons, never()).flush();
        verify(tasks, never()).flush();
    }

    @Test
    void propagatesLessonPositionFailuresFromInsertAndUpdateFlush() {
        DataIntegrityViolationException conflict = new DataIntegrityViolationException("Duplicate lesson position");
        when(courses.findByIdForUpdate(10L)).thenReturn(Optional.of(course));
        when(lessons.findCourseIdById(20L)).thenReturn(Optional.of(10L));
        when(lessons.findById(20L)).thenReturn(Optional.of(lesson));
        when(lessons.saveAndFlush(any(Lesson.class))).thenThrow(conflict);
        doThrow(conflict).when(lessons).flush();

        assertThatExceptionOfType(DataIntegrityViolationException.class)
                .isThrownBy(() -> service.createLesson(10, LESSON_FIELDS)).isSameAs(conflict);
        assertThatExceptionOfType(DataIntegrityViolationException.class)
                .isThrownBy(() -> service.updateLesson(20, LESSON_FIELDS)).isSameAs(conflict);
    }

    @Test
    void propagatesTaskPositionFailuresFromInsertAndUpdateFlush() {
        DataIntegrityViolationException conflict = new DataIntegrityViolationException("Duplicate task position");
        when(courses.findByIdForUpdate(10L)).thenReturn(Optional.of(course));
        when(lessons.findCourseIdById(20L)).thenReturn(Optional.of(10L));
        when(lessons.findById(20L)).thenReturn(Optional.of(lesson));
        when(tasks.findCourseIdById(30L)).thenReturn(Optional.of(10L));
        when(tasks.findById(30L)).thenReturn(Optional.of(task));
        when(tasks.saveAndFlush(any(Task.class))).thenThrow(conflict);
        doThrow(conflict).when(tasks).flush();

        assertThatExceptionOfType(DataIntegrityViolationException.class)
                .isThrownBy(() -> service.createTask(20, SQL_FIELDS)).isSameAs(conflict);
        assertThatExceptionOfType(DataIntegrityViolationException.class)
                .isThrownBy(() -> service.updateTask(30, SQL_FIELDS)).isSameAs(conflict);
    }

    @ParameterizedTest
    @ValueSource(strings = {"createLesson", "updateLesson", "createTask", "updateTask"})
    void configuresWritableTransactionsToRollBackOnPositionConflicts(String operation) throws Exception {
        Class<?> requestType = operation.endsWith("Lesson") ? LessonRequest.class : TaskRequest.class;
        var method = ContentService.class.getMethod(operation, long.class, requestType);
        var transaction = new AnnotationTransactionAttributeSource()
                .getTransactionAttribute(method, ContentService.class);

        assertThat(transaction).isNotNull();
        assertThat(transaction.isReadOnly()).isFalse();
        assertThat(transaction.getPropagationBehavior()).isEqualTo(TransactionDefinition.PROPAGATION_REQUIRED);
        assertThat(transaction.getIsolationLevel()).isEqualTo(TransactionDefinition.ISOLATION_READ_COMMITTED);
        assertThat(transaction.rollbackOn(new DataIntegrityViolationException("Duplicate position"))).isTrue();
    }

    @Test
    void rechecksLessonAndTaskExistenceAfterObtainingTheLock() {
        when(courses.findByIdForUpdate(10L)).thenReturn(Optional.of(course));
        when(lessons.findCourseIdById(20L)).thenReturn(Optional.of(10L));
        when(tasks.findCourseIdById(30L)).thenReturn(Optional.of(10L));
        assertError(() -> service.updateLesson(20, LESSON_FIELDS), 404, "CONTENT_NOT_FOUND");
        assertError(() -> service.createTask(20, SQL_FIELDS), 404, "CONTENT_NOT_FOUND");
        assertError(() -> service.updateTask(30, SQL_FIELDS), 404, "CONTENT_NOT_FOUND");
    }

    @ParameterizedTest
    @ValueSource(strings = {"no lessons", "no theory", "no tasks", "no reference", "blank title", "blank description"})
    void refusesToPublishAnIncompleteDraft(String missing) {
        when(courses.findByIdForUpdate(10L)).thenReturn(Optional.of(course));
        if (missing.equals("blank title")) {
            course.edit(" ", "Описание");
        } else {
            when(lessons.findByCourseIdOrderByOrderNum(10L))
                    .thenReturn(missing.equals("no lessons") ? List.of() : List.of(lesson));
            if (!missing.equals("no lessons")) {
                when(tasks.findByLessonCourseId(10L)).thenReturn(missing.equals("no tasks") ? List.of() : List.of(task));
            }
        }
        if (missing.equals("no theory")) {
            lesson.edit("Урок", 1, " \t ");
        } else if (missing.equals("no reference")) {
            task.edit(1, SQL, "Описание", EASY, "\r\n\r \t");
        } else if (missing.equals("blank description")) {
            task.edit(1, SQL, " ", EASY, "SELECT 1");
        }
        assertError(() -> service.publishCourse(10), 409, "COURSE_INCOMPLETE");
        assertThat(course.getStatus()).isEqualTo(DRAFT);
    }

    @Test
    void publishesOnceUnderLockAndReturnsPublishedCourseOnRepeat() {
        when(courses.findByIdForUpdate(10L)).thenReturn(Optional.of(course));
        when(lessons.findByCourseIdOrderByOrderNum(10L)).thenReturn(List.of(lesson));
        when(tasks.findByLessonCourseId(10L)).thenReturn(List.of(task));
        assertThat(service.publishCourse(10).status()).isEqualTo(PUBLISHED);
        assertThat(service.publishCourse(10).status()).isEqualTo(PUBLISHED);
        InOrder order = inOrder(courses, lessons, tasks);
        order.verify(courses).findByIdForUpdate(10L);
        order.verify(lessons).findByCourseIdOrderByOrderNum(10L);
        order.verify(tasks).findByLessonCourseId(10L);
        order.verify(courses).findByIdForUpdate(10L);
        verify(lessons).findByCourseIdOrderByOrderNum(10L);
    }

    @Test
    void readsPublicContentOnlyThroughPublishedQueriesAndResolvesInternalReference() {
        course.publish();
        when(courses.findByIdAndStatus(10L, PUBLISHED)).thenReturn(Optional.of(course));
        when(lessons.findByCourseIdOrderByOrderNum(10L)).thenReturn(List.of(lesson));
        when(lessons.findByIdAndCourseStatus(20L, PUBLISHED)).thenReturn(Optional.of(lesson));
        when(tasks.findByLessonIdOrderByOrderNum(20L)).thenReturn(List.of(task));
        when(tasks.findByIdAndLessonCourseStatus(30L, PUBLISHED)).thenReturn(Optional.of(task));
        assertThat(service.studentCourse(10).lessons()).hasSize(1);
        assertThat(service.studentLesson(20).tasks()).hasSize(1);
        assertThat(service.publishedTask(30).referenceAnswer()).isEqualTo("SELECT 1");
        assertThat(service.publishedTask(30).toString()).doesNotContain("SELECT 1");
        assertError(() -> service.studentCourse(99), 404, "CONTENT_NOT_FOUND");
        assertError(() -> service.studentLesson(99), 404, "CONTENT_NOT_FOUND");
        assertError(() -> service.publishedTask(99), 404, "CONTENT_NOT_FOUND");
    }

    @Test
    void hidesUnpublishedOrMissingCourseAndLessonWithTheSameError() {
        assertError(() -> service.studentCourse(10), 404, "CONTENT_NOT_FOUND");
        assertError(() -> service.studentLesson(20), 404, "CONTENT_NOT_FOUND");
        verifyNoInteractions(tasks);
    }

    private static <T> T identified(T entity, long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    private static void assertError(Runnable action, int status, String code) {
        assertThatExceptionOfType(ApiException.class).isThrownBy(action::run).satisfies(exception -> {
            assertThat(exception.error().status()).isEqualTo(status);
            assertThat(exception.error().code()).isEqualTo(code);
        });
    }
}
