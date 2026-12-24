package com.educationplatform.exception;

import com.educationplatform.entity.Course;

import static com.educationplatform.entity.TaskDifficulty.EASY;
import static com.educationplatform.entity.TaskLanguage.SQL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.educationplatform.PostgresTestDatabase;
import com.educationplatform.dto.ContentDtos.CourseRequest;
import com.educationplatform.dto.ContentDtos.LessonRequest;
import com.educationplatform.dto.ContentDtos.TaskRequest;
import com.educationplatform.service.ContentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.postgresql.util.PSQLException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("order-it")
@EnabledIfSystemProperty(named = "content.postgres.it", matches = "true|local")
class ContentOrderConflictIT {
    private static final PostgresTestDatabase DATABASE =
            new PostgresTestDatabase("content.postgres.it", "order_it");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        DATABASE.configure(registry);
    }

    @AfterAll
    static void releaseDatabase() {
        DATABASE.close();
    }

    @Autowired private ContentService service;
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    // No outer test transaction. The follow-up reads observe committed state.
    @ParameterizedTest
    @CsvSource({"lesson,POST", "lesson,PUT", "task,POST", "task,PUT"})
    void duplicateOrderRollsBackAndReturnsConflict(String resource, String method) throws Exception {
        long course = service.createCourse(new CourseRequest("Course", "Description")).id();
        long lesson = service.createLesson(course, new LessonRequest("First", 1, "Theory")).id();
        long secondLesson = service.createLesson(course, new LessonRequest("Second", 2, "Theory")).id();
        service.createTask(lesson, new TaskRequest(1, SQL, "First", EASY, "SELECT 1"));
        long secondTask = service.createTask(lesson, new TaskRequest(2, SQL, "Second", EASY, "SELECT 2")).id();
        var lessons = service.adminLessons(course);
        var tasks = service.adminTasks(lesson);
        boolean isLesson = resource.equals("lesson");
        String collection = isLesson ? "/courses/" + course + "/lessons" : "/lessons/" + lesson + "/tasks";
        String item = isLesson ? "/lessons/" + secondLesson : "/tasks/" + secondTask;
        Object body = isLesson ? new LessonRequest("Changed", 1, "Changed")
                : new TaskRequest(1, SQL, "Changed", EASY, "SELECT 3");
        String root = "/api/v1/admin";
        var request = method.equals("POST") ? post(root + collection) : put(root + item);
        var result = mvc.perform(request.with(user("admin").roles("ADMIN")).with(csrf())
                .contentType("application/json").content(json.writeValueAsBytes(body))).andReturn();
        assertThat(service.adminLessons(course)).isEqualTo(lessons);
        assertThat(service.adminTasks(lesson)).isEqualTo(tasks);
        assertThat(result.getResolvedException()).isInstanceOf(DataIntegrityViolationException.class);
        var violation = (ConstraintViolationException) result.getResolvedException().getCause();
        var pg = (PSQLException) violation.getSQLException();
        String constraint = pg.getServerErrorMessage().getConstraint();
        assertThat(pg.getSQLState()).isEqualTo("23505");
        assertThat(constraint).isEqualTo(isLesson ? "uq_lessons_course_order" : "uq_tasks_lesson_order");
        assertThat(result.getResponse().getStatus())
                .as("Hibernate=%s PostgreSQL=%s SQLSTATE=%s", violation.getConstraintName(), constraint, pg.getSQLState())
                .isEqualTo(409);
        var response = json.readTree(result.getResponse().getContentAsByteArray());
        assertThat(response.path("code").asText()).isEqualTo("ORDER_CONFLICT");
        assertThat(response.toString()).doesNotContain(constraint, "23505", "INSERT", "UPDATE");
    }
}
