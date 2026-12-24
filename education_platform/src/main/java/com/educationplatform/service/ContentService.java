package com.educationplatform.service;


import static com.educationplatform.entity.CourseStatus.DRAFT;
import static com.educationplatform.entity.CourseStatus.PUBLISHED;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.educationplatform.dto.ContentDtos.AdminCourse;
import com.educationplatform.dto.ContentDtos.AdminLesson;
import com.educationplatform.dto.ContentDtos.AdminTask;
import com.educationplatform.dto.ContentDtos.CourseRequest;
import com.educationplatform.dto.ContentDtos.LessonRequest;
import com.educationplatform.dto.ContentDtos.LessonSummary;
import com.educationplatform.dto.ContentDtos.PageResponse;
import com.educationplatform.dto.ContentDtos.StudentCourse;
import com.educationplatform.dto.ContentDtos.StudentCourseDetails;
import com.educationplatform.dto.ContentDtos.StudentLesson;
import com.educationplatform.dto.ContentDtos.StudentTask;
import com.educationplatform.dto.ContentDtos.TaskRequest;
import com.educationplatform.entity.Course;
import com.educationplatform.repository.CourseRepository;
import com.educationplatform.entity.Lesson;
import com.educationplatform.repository.LessonRepository;
import com.educationplatform.entity.Task;
import com.educationplatform.entity.TaskLanguage;
import com.educationplatform.repository.TaskRepository;
import com.educationplatform.exception.ApiError;
import com.educationplatform.exception.ApiException;
import com.educationplatform.exception.ApiPageRequest;
import jakarta.validation.Validator;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ContentService {

    private final CourseRepository courses;
    private final LessonRepository lessons;
    private final TaskRepository tasks;
    private final Validator validator;

    public ContentService(CourseRepository courses, LessonRepository lessons, TaskRepository tasks, Validator validator) {
        this.courses = courses;
        this.lessons = lessons;
        this.tasks = tasks;
        this.validator = validator;
    }

    public PageResponse<AdminCourse> adminCourses(int page, int size) {
        return PageResponse.from(courses.findAll(coursePage(page, size)).map(ContentService::adminCourse));
    }

    @Transactional
    public AdminCourse createCourse(CourseRequest request) {
        return adminCourse(courses.save(new Course(request.title(), request.description())));
    }

    public AdminCourse adminCourse(long id) {
        return adminCourse(requireCourse(id));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminCourse updateCourse(long id, CourseRequest request) {
        Course course = lockDraft(id);
        course.edit(request.title(), request.description());
        return adminCourse(course);
    }

    public List<AdminLesson> adminLessons(long courseId) {
        requireCourse(courseId);
        return lessons.findByCourseIdOrderByOrderNum(courseId).stream().map(ContentService::adminLesson).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminLesson createLesson(long courseId, LessonRequest request) {
        Course course = lockDraft(courseId);
        Lesson lesson = new Lesson(course, request.title(), request.orderNum(), request.theoryText());
        return adminLesson(lessons.saveAndFlush(lesson));
    }

    public AdminLesson adminLesson(long id) {
        return adminLesson(requireLesson(id));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminLesson updateLesson(long id, LessonRequest request) {
        // Resolve only the parent ID before locking so Hibernate has no stale course instance.
        Long courseId = lessons.findCourseIdById(id).orElseThrow(ContentService::notFound);
        lockDraft(courseId);
        Lesson lesson = requireLessonInCourse(id, courseId);
        lesson.edit(request.title(), request.orderNum(), request.theoryText());
        lessons.flush();
        return adminLesson(lesson);
    }

    public List<AdminTask> adminTasks(long lessonId) {
        requireLesson(lessonId);
        return tasks.findByLessonIdOrderByOrderNum(lessonId).stream().map(ContentService::adminTask).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminTask createTask(long lessonId, TaskRequest request) {
        Long courseId = lessons.findCourseIdById(lessonId).orElseThrow(ContentService::notFound);
        lockDraft(courseId);
        Lesson lesson = requireLessonInCourse(lessonId, courseId);
        return adminTask(tasks.saveAndFlush(new Task(lesson, request.orderNum(), request.language(),
                request.description(), request.difficulty(), request.referenceAnswer())));
    }

    public AdminTask adminTask(long id) {
        return adminTask(requireTask(id));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminTask updateTask(long id, TaskRequest request) {
        Long courseId = tasks.findCourseIdById(id).orElseThrow(ContentService::notFound);
        lockDraft(courseId);
        Task task = requireTask(id);
        if (!courseId.equals(task.getLesson().getCourse().getId())) {
            throw notFound();
        }
        task.edit(request.orderNum(), request.language(), request.description(),
                request.difficulty(), request.referenceAnswer());
        tasks.flush();
        return adminTask(task);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminCourse publishCourse(long id) {
        Course course = lockCourse(id);
        if (course.getStatus() == PUBLISHED) {
            return adminCourse(course);
        }
        if (!validator.validate(new CourseRequest(course.getTitle(), course.getDescription())).isEmpty()) {
            throw incomplete("Заполните название и описание курса.");
        }
        List<Lesson> courseLessons = lessons.findByCourseIdOrderByOrderNum(id);
        if (courseLessons.isEmpty()) {
            throw incomplete("Добавьте хотя бы один урок.");
        }
        Map<Long, List<Task>> byLesson = tasks.findByLessonCourseId(id).stream()
                .collect(Collectors.groupingBy(task -> task.getLesson().getId()));
        for (Lesson lesson : courseLessons) {
            LessonRequest fields = new LessonRequest(lesson.getTitle(), lesson.getOrderNum(), lesson.getTheoryText());
            if (!validator.validate(fields).isEmpty() || lesson.getTheoryText().strip().isEmpty()) {
                throw incomplete("Заполните название и теорию каждого урока.");
            }
            List<Task> lessonTasks = byLesson.getOrDefault(lesson.getId(), List.of());
            if (lessonTasks.isEmpty()) {
                throw incomplete("Добавьте хотя бы одну задачу к каждому уроку.");
            }
            if (lessonTasks.stream().anyMatch(this::incompleteTask)) {
                throw incomplete("Заполните поля и эталон каждой задачи.");
            }
        }
        course.publish();
        return adminCourse(course);
    }

    public PageResponse<StudentCourse> studentCourses(int page, int size) {
        return PageResponse.from(courses.findByStatus(PUBLISHED, coursePage(page, size))
                .map(course -> new StudentCourse(course.getId(), course.getTitle(), course.getDescription())));
    }

    public StudentCourseDetails studentCourse(long id) {
        Course course = courses.findByIdAndStatus(id, PUBLISHED).orElseThrow(ContentService::notFound);
        List<LessonSummary> summaries = lessons.findByCourseIdOrderByOrderNum(id).stream()
                .map(lesson -> new LessonSummary(lesson.getId(), lesson.getTitle(), lesson.getOrderNum()))
                .toList();
        return new StudentCourseDetails(course.getId(), course.getTitle(), course.getDescription(), summaries);
    }

    public StudentLesson studentLesson(long id) {
        Lesson lesson = lessons.findByIdAndCourseStatus(id, PUBLISHED).orElseThrow(ContentService::notFound);
        List<StudentTask> publicTasks = tasks.findByLessonIdOrderByOrderNum(id).stream()
                .map(task -> new StudentTask(task.getId(), id, task.getOrderNum(), task.getLanguage(),
                        task.getDescription(), task.getDifficulty())).toList();
        return new StudentLesson(lesson.getId(), lesson.getCourse().getId(), lesson.getTitle(), lesson.getOrderNum(),
                lesson.getTheoryText(), publicTasks);
    }

    // Internal Content contract for the trainer. The reference is unavailable through student DTOs.
    public PublishedTask publishedTask(long id) {
        Task task = tasks.findByIdAndLessonCourseStatus(id, PUBLISHED).orElseThrow(ContentService::notFound);
        return new PublishedTask(task.getId(), task.getLesson().getId(), task.getLesson().getCourse().getId(),
                task.getLanguage(), task.getReferenceAnswer());
    }

    public record PublishedTask(Long id, Long lessonId, Long courseId, TaskLanguage language, String referenceAnswer) {
        @Override
        public String toString() {
            return "PublishedTask[id=" + id + ", lessonId=" + lessonId + ", courseId=" + courseId
                    + ", language=" + language + "]";
        }
    }

    private boolean incompleteTask(Task task) {
        TaskRequest fields = new TaskRequest(task.getOrderNum(), task.getLanguage(), task.getDescription(),
                task.getDifficulty(), task.getReferenceAnswer());
        return !validator.validate(fields).isEmpty()
                || task.getReferenceAnswer().replace("\r\n", "\n").replace('\r', '\n').strip().isEmpty();
    }

    private Course lockCourse(long id) {
        return courses.findByIdForUpdate(id).orElseThrow(ContentService::notFound);
    }

    private Course lockDraft(long id) {
        Course course = lockCourse(id);
        if (course.getStatus() != DRAFT) {
            throw new ApiException(new ApiError(HttpStatus.CONFLICT, "COURSE_PUBLISHED",
                    "Опубликованный курс и его материалы нельзя изменять."));
        }
        return course;
    }

    private Course requireCourse(long id) {
        return courses.findById(id).orElseThrow(ContentService::notFound);
    }

    private Lesson requireLesson(long id) {
        return lessons.findById(id).orElseThrow(ContentService::notFound);
    }

    private Lesson requireLessonInCourse(long lessonId, long courseId) {
        Lesson lesson = requireLesson(lessonId);
        if (!lesson.getCourse().getId().equals(courseId)) {
            throw notFound();
        }
        return lesson;
    }

    private Task requireTask(long id) {
        return tasks.findById(id).orElseThrow(ContentService::notFound);
    }

    private static PageRequest coursePage(int page, int size) {
        return ApiPageRequest.of(page, size, Sort.by("id"));
    }

    private static AdminCourse adminCourse(Course course) {
        return new AdminCourse(course.getId(), course.getTitle(), course.getDescription(), course.getStatus());
    }

    private static AdminLesson adminLesson(Lesson lesson) {
        return new AdminLesson(lesson.getId(), lesson.getCourse().getId(), lesson.getTitle(), lesson.getOrderNum(),
                lesson.getTheoryText());
    }

    private static AdminTask adminTask(Task task) {
        return new AdminTask(task.getId(), task.getLesson().getId(), task.getOrderNum(), task.getLanguage(),
                task.getDescription(), task.getDifficulty(), task.getReferenceAnswer());
    }

    private static ApiException notFound() {
        return new ApiException(new ApiError(HttpStatus.NOT_FOUND, "CONTENT_NOT_FOUND", "Материал не найден."));
    }

    private static ApiException incomplete(String message) {
        return new ApiException(new ApiError(HttpStatus.CONFLICT, "COURSE_INCOMPLETE", message));
    }
}
