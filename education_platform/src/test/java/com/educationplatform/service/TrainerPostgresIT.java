package com.educationplatform.service;


import static com.educationplatform.entity.TaskDifficulty.EASY;
import static com.educationplatform.entity.TaskLanguage.JAVA;
import static com.educationplatform.entity.TaskLanguage.SQL;
import static com.educationplatform.dto.TrainerDtos.Verdict.ACCEPTED;
import static com.educationplatform.dto.TrainerDtos.Verdict.INCORRECT;
import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.SQLException;
import java.util.Map;
import java.util.List;
import com.educationplatform.repository.StudentAnalyticsRepository.Activity;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;

import com.educationplatform.dto.ContentDtos.CourseRequest;
import com.educationplatform.dto.ContentDtos.LessonRequest;
import com.educationplatform.dto.ContentDtos.TaskRequest;
import com.educationplatform.dto.Credentials;
import com.educationplatform.entity.User;
import com.educationplatform.repository.UserRepository;
import com.educationplatform.entity.UserRole;
import com.educationplatform.exception.ApiException;
import com.educationplatform.repository.AttemptRepository;
import com.educationplatform.repository.ProgressRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import com.educationplatform.PostgresTestDatabase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;

@EnabledIfSystemProperty(named = "trainer.postgres.it", matches = "true|local")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("trainer-it")
class TrainerPostgresIT {
    private static final String PASSWORD = "isolated-test-password";

    private static final PostgresTestDatabase DATABASE =
            new PostgresTestDatabase("trainer.postgres.it", "trainer_it");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        DATABASE.configure(registry);
    }

    @AfterAll
    static void releaseDatabase() {
        DATABASE.close();
    }

    @Autowired private TrainerService trainer;
    @Autowired private AccountService accounts;
    @Autowired private ContentService content;
    @Autowired private UserRepository users;
    @Autowired private AttemptRepository attempts;
    @Autowired private ProgressRepository progress;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TransactionTemplate transaction;
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @Test
    void appliesV1AndEnforcesForeignKeyAndIdempotencyUniqueness() {
        assertThat(jdbc.queryForObject("SELECT current_database()", String.class)).isEqualTo(DATABASE.name());
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success", Long.class))
                .isEqualTo(1L);
        Fixture fixture = fixture();
        long user = student();
        String key = UUID.randomUUID().toString();
        trainer.submit(user, fixture.sqlTask(), "SELECT 1", key);
        assertThatThrownBy(() -> insertAttempt(user, fixture.javaTask(), key))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertAttempt(user, Long.MAX_VALUE, null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void concurrentAcceptedTasksCountEachLessonOnceAndProgressIsPrivate() throws Exception {
        Fixture fixture = fixture();
        long user = student();
        long other = student();
        assertThat(trainer.courseProgress(user, fixture.course()).percent()).isZero();
        var submissions = runConcurrently(
                () -> trainer.submit(user, fixture.sqlTask(), "SELECT 1", null),
                () -> trainer.submit(user, fixture.javaTask(), "return 1;", null));
        assertThat(submissions.first().verdict()).isEqualTo(ACCEPTED);
        assertThat(submissions.second().verdict()).isEqualTo(ACCEPTED);
        assertThat(trainer.courseProgress(user, fixture.course()).percent()).isEqualTo(50);
        assertThat(trainer.courseProgress(user, fixture.course()).lessons())
                .extracting(item -> item.completed()).containsExactly(true, false);
        assertThat(trainer.submit(user, fixture.sqlTask(), "select 1", null).verdict()).isEqualTo(INCORRECT);
        trainer.submit(user, fixture.sqlTask(), "SELECT 1", null);
        assertThat(trainer.courseProgress(user, fixture.course()).completedLessons()).isEqualTo(1);
        var history = trainer.history(user, fixture.sqlTask(), 0, 20);
        assertThat(history.totalElements()).isEqualTo(3);
        assertThat(history.items()).hasSize(3).allSatisfy(item -> {
            assertThat(item.courseId()).isEqualTo(fixture.course());
            assertThat(item.lessonId()).isEqualTo(fixture.firstLesson());
            assertThat(item.taskId()).isEqualTo(fixture.sqlTask());
        });
        assertThat(trainer.history(other, null, 0, 20).items()).isEmpty();
        assertThat(trainer.courseProgress(other, fixture.course()).percent()).isZero();
        trainer.submit(user, fixture.lastTask(), "SELECT 2", null);
        assertThat(trainer.courseProgress(user, fixture.course()).percent()).isEqualTo(100);
        assertThat(progress.findByUserIdAndCourseId(user, fixture.course()).orElseThrow().getCompletedLessons())
                .isEqualTo(2);
    }

    @Test
    void concurrentReplayReturnsSameImmutableAttemptAndDifferentRawTextConflicts() throws Exception {
        Fixture fixture = fixture();
        long user = student();
        String key = UUID.randomUUID().toString();
        String raw = "  SELECT 1\r\n";
        var submissions = runConcurrently(() -> trainer.submit(user, fixture.sqlTask(), raw, key),
                () -> trainer.submit(user, fixture.sqlTask(), raw, key));
        var first = submissions.first();
        assertThat(submissions.second()).isEqualTo(first);
        var replay = trainer.submit(user, fixture.sqlTask(), raw, key);
        assertThat(replay).isEqualTo(first);
        assertThat(trainer.history(user, null, 0, 20).totalElements()).isEqualTo(1);
        assertThatThrownBy(() -> trainer.submit(user, fixture.sqlTask(), raw.strip(), key))
                .isInstanceOfSatisfying(ApiException.class, error -> assertThat(error.error().status()).isEqualTo(409));
        assertThatThrownBy(() -> trainer.submit(user, fixture.javaTask(), raw, key))
                .isInstanceOfSatisfying(ApiException.class, error -> assertThat(error.error().status()).isEqualTo(409));
        transaction.executeWithoutResult(status -> {
            var attempt = attempts.findById(first.id()).orElseThrow();
            ReflectionTestUtils.setField(attempt, "submittedCode", "changed");
            attempts.flush();
        });
        assertThat(trainer.history(user, null, 0, 20).items().getFirst().submittedCode()).isEqualTo(raw);
        assertThat(trainer.submit(student(), fixture.sqlTask(), raw, key).id()).isNotEqualTo(first.id());
    }

    @Test
    void rollsBackNewAttemptAndProgressChangeOnActualProgressCheckViolation() {
        Fixture fixture = fixture();
        long user = student();
        trainer.submit(user, fixture.sqlTask(), "SELECT 1", null);
        assertThat(jdbc.queryForObject("SELECT current_database()", String.class)).isEqualTo(DATABASE.name());
        // Only this fixture in the isolated test schema rejects a completed lesson.
        jdbc.execute("""
                ALTER TABLE progress ADD CONSTRAINT trainer_it_progress_guard
                CHECK (user_id <> %d OR completed_lessons = 0)
                """.formatted(user));
        assertThatThrownBy(() -> trainer.submit(user, fixture.javaTask(), "return 1;", null))
                .isInstanceOfSatisfying(DataIntegrityViolationException.class, failure ->
                        assertThat(failure.getMostSpecificCause()).isInstanceOfSatisfying(SQLException.class,
                                cause -> assertThat(cause.getSQLState()).isEqualTo("23514")));
        assertThat(trainer.history(user, fixture.javaTask(), 0, 20).items()).isEmpty();
        assertThat(trainer.courseProgress(user, fixture.course()).completedLessons()).isZero();
    }

    @Test
    void publishesAndTrainsThroughHttpWithRealAccountsAndDatabase() throws Exception {
        String adminLogin = fixtureLogin();
        accounts.ensureDemoAdmin(new Credentials(adminLogin, "Иван Иванов", PASSWORD));
        accounts.ensureDemoAdmin(new Credentials(adminLogin, "Иван Иванов", "different-test-password"));
        var admin = httpBasic(adminLogin, PASSWORD);
        mvc.perform(get("/api/v1/auth/me").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        String studentLogin = fixtureLogin();
        String otherLogin = fixtureLogin();
        long studentId = register(studentLogin);
        register(otherLogin);
        assertThatThrownBy(() -> accounts.ensureDemoAdmin(new Credentials(studentLogin, "Иван Иванов", PASSWORD)))
                .isInstanceOf(IllegalStateException.class);
        var student = httpBasic(studentLogin, PASSWORD);
        var other = httpBasic(otherLogin, PASSWORD);
        mvc.perform(get("/api/v1/auth/me").with(student)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STUDENT"));
        mvc.perform(get("/api/v1/admin/courses").with(student)).andExpect(status().isForbidden());

        String coursesPath = "/api/v1/admin/courses";
        long courseId = createdId(jsonPost(post(coursesPath).with(admin),
                Map.of("title", "Mixed course", "description", "SQL and Java")), "DRAFT");
        String studentCourse = "/api/v1/courses/" + courseId;
        mvc.perform(get(studentCourse).with(student)).andExpect(status().isNotFound());
        String lessonsPath = coursesPath + "/" + courseId + "/lessons";
        long sqlLesson = addLesson(admin, lessonsPath, "SQL", 1);
        long javaLesson = addLesson(admin, lessonsPath, "Java", 2);
        long sqlTask = addTask(admin, sqlLesson, "SQL", "SELECT 1");
        long javaTask = addTask(admin, javaLesson, "JAVA", "return 1;");
        mvc.perform(withCsrf(post(coursesPath + "/" + courseId + "/publish").with(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"));
        var catalog = response(mvc.perform(get("/api/v1/courses").with(student)).andExpect(status().isOk()));
        assertThat(catalog.path("items").findValuesAsText("id")).contains(Long.toString(courseId));
        mvc.perform(get(studentCourse).with(student)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lessons[0].id").value((int) sqlLesson))
                .andExpect(jsonPath("$.lessons[1].id").value((int) javaLesson));
        mvc.perform(get("/api/v1/lessons/{id}", sqlLesson).with(student)).andExpect(status().isOk())
                .andExpect(jsonPath("$.tasks[0].id").value((int) sqlTask))
                .andExpect(jsonPath("$.tasks[0].referenceAnswer").doesNotExist());

        String progressPath = "/api/v1/me/courses/" + courseId + "/progress";
        String historyPath = "/api/v1/me/attempts";
        mvc.perform(get(progressPath).with(student)).andExpect(status().isOk())
                .andExpect(jsonPath("$.percent").value(0));
        var sqlRequest = post("/api/v1/tasks/{id}/attempts", sqlTask);
        mvc.perform(sqlRequest.with(student).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("submittedCode", "SELECT 1"))))
                .andExpect(status().isForbidden());
        var accepted = response(submitAnswer(student, sqlTask, " SELECT 1\r\n")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.verdict").value("ACCEPTED"))
                .andExpect(jsonPath("$.referenceAnswer").doesNotExist()));
        long attemptId = accepted.path("id").asLong();
        mvc.perform(get(progressPath).with(student)).andExpect(status().isOk())
                .andExpect(jsonPath("$.percent").value(50));
        submitAnswer(student, sqlTask, "select 1").andExpect(status().isCreated())
                .andExpect(jsonPath("$.verdict").value("INCORRECT"));
        submitAnswer(student, javaTask, "return 1;").andExpect(status().isCreated())
                .andExpect(jsonPath("$.verdict").value("ACCEPTED"));
        mvc.perform(get(historyPath).param("taskId", Long.toString(sqlTask)).with(student))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[1].submittedCode").value(" SELECT 1\r\n"));
        mvc.perform(get(progressPath).with(student)).andExpect(status().isOk())
                .andExpect(jsonPath("$.percent").value(100));
        mvc.perform(get(historyPath).param("userId", Long.toString(studentId)).with(other))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(get(progressPath).param("userId", Long.toString(studentId)).with(other))
                .andExpect(status().isOk()).andExpect(jsonPath("$.percent").value(0));
        assertThat(jdbc.queryForObject("SELECT user_id FROM attempts WHERE id = ?", Long.class, attemptId))
                .isEqualTo(studentId);
        assertThat(jdbc.queryForObject("SELECT submitted_code FROM attempts WHERE id = ?", String.class, attemptId))
                .isEqualTo(" SELECT 1\r\n");
        assertThat(progress.findByUserIdAndCourseId(studentId, courseId).orElseThrow().getCompletedLessons())
                .isEqualTo(2);
    }

    private long register(String login) throws Exception {
        return register(login, "Кузнецова Анна Вадимовна");
    }

    private long register(String login, String fullName) throws Exception {
        return response(jsonPost(post("/api/v1/auth/register"),
                Map.of("fullName", fullName, "login", login, "password", PASSWORD, "role", "ADMIN"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())).path("id").asLong();
    }

    private long addLesson(RequestPostProcessor admin, String path, String title, int order) throws Exception {
        return response(jsonPost(post(path).with(admin),
                Map.of("title", title, "orderNum", order, "theoryText", "Theory"))
                .andExpect(status().isCreated())).path("id").asLong();
    }

    private long addTask(RequestPostProcessor admin, long lesson, String language, String reference) throws Exception {
        return response(jsonPost(post("/api/v1/admin/lessons/{id}/tasks", lesson).with(admin),
                Map.of("orderNum", 1, "language", language, "description", "Text exercise",
                        "difficulty", "EASY", "referenceAnswer", reference))
                .andExpect(status().isCreated())).path("id").asLong();
    }

    private long createdId(ResultActions result, String expectedStatus) throws Exception {
        return response(result.andExpect(status().isCreated()).andExpect(jsonPath("$.status").value(expectedStatus)))
                .path("id").asLong();
    }

    private ResultActions submitAnswer(RequestPostProcessor student, long task, String code) throws Exception {
        return jsonPost(post("/api/v1/tasks/{id}/attempts", task).with(student), Map.of("submittedCode", code));
    }

    private ResultActions jsonPost(MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        return mvc.perform(withCsrf(request).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(body)));
    }

    private MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder request) throws Exception {
        var issued = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        Cookie cookie = issued.getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        JsonNode token = json.readTree(issued.getContentAsByteArray());
        return request.cookie(cookie).header("X-XSRF-TOKEN", token.path("token").asText());
    }

    private JsonNode response(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }

    private static String fixtureLogin() {
        return "s" + UUID.randomUUID();
    }

    private long student() {
        return users.saveAndFlush(new User(fixtureLogin(), "Иван Иванов", "fixture", UserRole.STUDENT)).getId();
    }

    @Autowired private StudentAnalyticsService analytics;

    @Test
    void analyticsCountsStudentsOnceAndMatchesPersonalProgress() throws Exception {
        var before = analytics.students(0, 1, null, null, Activity.ALL).summary();
        long first = student(), second = student(), idle = student();
        String login = "analytics-admin";
        accounts.ensureDemoAdmin(new Credentials(login, "Иван Иванов", PASSWORD));
        var admin = httpBasic(login, PASSWORD);
        for (long id : List.of(users.findByLogin(login).orElseThrow().getId(), Long.MAX_VALUE)) {
            mvc.perform(get("/api/v1/admin/analytics/students/{id}/courses", id).with(admin))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("STUDENT_NOT_FOUND"));
        }
        var course = fixture();
        long draft = content.createCourse(new CourseRequest("Draft", "Hidden")).id();
        String key = UUID.randomUUID().toString();
        trainer.submit(first, course.lastTask(), "SELECT 2", key);
        trainer.submit(first, course.lastTask(), "SELECT 2", key);
        trainer.submit(first, course.lastTask(), "SELECT 2", null);
        trainer.submit(first, course.lastTask(), "wrong", null);
        trainer.submit(second, course.sqlTask(), "wrong", null);

        long count = attempts.count(), stored = progress.count();
        var summary = analytics.students(0, 1, null, null, Activity.ALL).summary();
        assertThat(summary.studentsTotal()).isEqualTo(before.studentsTotal() + 3);
        assertThat(summary.studentsWithAttempts()).isEqualTo(before.studentsWithAttempts() + 2);
        assertThat(summary.courseCompletions()).isEqualTo(before.courseCompletions());
        mvc.perform(get("/api/v1/admin/analytics/students?size=1").with(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.summary.studentsTotal").value((int) summary.studentsTotal()));
        mvc.perform(get("/api/v1/admin/analytics/students/{id}/courses", first).with(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.studentId").value((int) first))
                .andExpect(jsonPath("$.items[*].referenceAnswer").doesNotExist());
        var empty = analytics.students(1000, 1, null, null, Activity.ALL);
        assertThat(empty.summary()).isEqualTo(summary);
        assertThat(empty.items()).isEmpty();
        var details = analytics.courses(first, 0, 100);
        assertThat(details.items()).noneMatch(c -> c.courseId() == draft);
        var row = details.items().stream().filter(c -> c.courseId() == course.course()).findFirst().orElseThrow();
        assertThat(row.taskPercent()).isEqualTo(33);
        assertThat(row.lessonPercent()).isEqualTo(50);
        assertThat(row.completedLessons()).isEqualTo(trainer.courseProgress(first, course.course()).completedLessons());
        assertThat(row.correctAttempts()).isEqualTo(2);
        assertThat(row.incorrectAttempts()).isOne();
        assertThat(analytics.courses(idle, 0, 100).items()).isNotEmpty()
                .allMatch(c -> c.lessonPercent() == 0 && c.taskPercent() == 0);
        assertThat(analytics.courses(first, 1000, 1).totalElements()).isEqualTo(details.totalElements());
        assertThat(attempts.count()).isEqualTo(count);
        assertThat(progress.count()).isEqualTo(stored);
        for (long id : List.of(first, second)) {
            trainer.submit(id, course.sqlTask(), "SELECT 1", null);
            trainer.submit(id, course.javaTask(), "return 1;", null);
            trainer.submit(id, course.lastTask(), "SELECT 2", null);
        }
        assertThat(analytics.students(1, 1, null, null, Activity.ALL).summary().courseCompletions()).isEqualTo(before.courseCompletions() + 2);
    }

    @Test
    void analyticsSeesOnlyCommittedAttemptsAndProgress() throws Exception {
        long user = student();
        var course = fixture();
        var saved = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var executor = Executors.newSingleThreadExecutor()) {
            var writer = executor.submit(() -> transaction.executeWithoutResult(status -> {
                trainer.submit(user, course.lastTask(), "SELECT 2", null);
                saved.countDown();
                awaitRelease(release);
            }));
            try {
                assertThat(saved.await(10, SECONDS)).isTrue();
                var pending = analytics.courses(user, 0, 100).items().stream()
                        .filter(c -> c.courseId() == course.course()).findFirst().orElseThrow();
                assertThat(pending.correctAttempts()).isZero();
                assertThat(pending.completedLessons()).isZero();
            } finally {
                release.countDown();
            }
            writer.get(10, SECONDS);
        }
        var committed = analytics.courses(user, 0, 100).items().stream()
                .filter(c -> c.courseId() == course.course()).findFirst().orElseThrow();
        assertThat(committed.correctAttempts()).isOne();
        assertThat(committed.completedLessons()).isOne();
    }

    @Test
    void analyticsSearchFiltersBeforePagingWithoutChangingGlobalSummary() throws Exception {
        String login = "filter-admin";
        accounts.ensureDemoAdmin(new Credentials(login, "Иван Иванов", PASSWORD));
        var admin = httpBasic(login, PASSWORD);
        String path = "/api/v1/admin/analytics/students";
        long active = register("alice_1", "Широков Пётр Сергеевич");
        long idle = register("anna", "Широков Пётр Сергеевич");
        var course = fixture();
        trainer.submit(active, course.sqlTask(), "wrong", null);
        var all = analytics.students(0, 1, null, null, Activity.ALL);
        assertThat(all.items().getFirst().studentId()).isEqualTo(idle);
        assertThat(analytics.students(1, 1, null, null, Activity.ALL).items().getFirst().studentId())
                .isEqualTo(active);
        var match = analytics.students(0, 1, active, null, Activity.WITH_ATTEMPTS);
        assertThat(match.totalElements()).isOne();
        assertThat(match.summary()).isEqualTo(all.summary());
        assertThat(match.items().getFirst().login()).isEqualTo("alice_1");
        assertThat(all.items().getFirst().fullName()).isEqualTo(match.items().getFirst().fullName());
        assertThat(analytics.students(0, 1, idle, null, Activity.WITHOUT_ATTEMPTS).totalElements()).isOne();
        assertThat(analytics.students(0, 1, active, null, Activity.WITHOUT_ATTEMPTS).totalElements()).isZero();
        assertThat(analytics.students(0, 1, active, null, Activity.COMPLETED).totalElements()).isZero();
        var empty = analytics.students(1, 1, active, null, Activity.ALL);
        assertThat(empty.totalElements()).isOne();
        assertThat(empty.items()).isEmpty();
        assertThat(empty.summary()).isEqualTo(all.summary());
        for (String part : List.of("РоКоВ", "ПЁТ", "ГЕЕВИЧ", "Широков   Пётр")) {
            String query = org.springframework.web.util.UriUtils.encode(part, java.nio.charset.StandardCharsets.UTF_8);
            mvc.perform(get(path).with(admin).header("X-Student-Search", query)
                            .param("activity", "WITH_ATTEMPTS").param("size", "1"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.items[0].login").value("alice_1"))
                    .andExpect(jsonPath("$.items[0].fullName").value("Широков Пётр Сергеевич"))
                    .andExpect(jsonPath("$.summary.studentsTotal").value((int) all.summary().studentsTotal()));
        }
        var second = analytics.students(1, 1, null, "пёт", Activity.ALL);
        assertThat(second.totalElements()).isEqualTo(2);
        assertThat(second.items().getFirst().studentId()).isEqualTo(active);
        assertThat(second.summary()).isEqualTo(all.summary());
        for (String address : List.of(login, "absent")) {
            mvc.perform(get(path).with(admin).header("X-Student-Search", address))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0))
                    .andExpect(jsonPath("$.items").isEmpty());
        }
        trainer.submit(active, course.sqlTask(), "SELECT 1", null);
        trainer.submit(active, course.javaTask(), "return 1;", null);
        trainer.submit(active, course.lastTask(), "SELECT 2", null);
        var result = mvc.perform(get(path).with(admin).param("activity", "COMPLETED")
                        .header("X-Student-Search", " ALICE_1 "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].studentId").value((int) active))
                .andExpect(jsonPath("$.items[0].login").value("alice_1"))
                .andExpect(jsonPath("$.items[0].completedCourses").value(1))
                .andReturn().getResponse().getContentAsString();
        assertThat(result).doesNotContain("submittedCode", "passwordHash");
    }

    private Fixture fixture() {
        long course = content.createCourse(new CourseRequest("Trainer", "Test fixture")).id();
        long first = content.createLesson(course, new LessonRequest("Первый урок", 1, "Теория")).id();
        long second = content.createLesson(course, new LessonRequest("Второй урок", 2, "Теория")).id();
        long sql = content.createTask(first, new TaskRequest(1, SQL, "Задание SQL", EASY, "SELECT 1")).id();
        long java = content.createTask(first, new TaskRequest(2, JAVA, "Задание Java", EASY, "return 1;")).id();
        long last = content.createTask(second, new TaskRequest(1, SQL, "Задание SQL", EASY, "SELECT 2")).id();
        content.publishCourse(course);
        return new Fixture(course, first, sql, java, last);
    }

    private void insertAttempt(long user, long task, String key) {
        jdbc.update("""
                INSERT INTO attempts (user_id, task_id, submitted_code, is_correct, submitted_at, idempotency_key)
                VALUES (?, ?, 'fixture', false, CURRENT_TIMESTAMP, ?)
                """, user, task, key);
    }

    private <T> ConcurrentResults<T> runConcurrently(Supplier<T> first, Supplier<T> second) throws Exception {
        var holder = new CompletableFuture<Integer>();
        var waiter = new CompletableFuture<Integer>();
        var release = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var one = executor.submit((Callable<T>) () -> transaction.execute(status -> {
                int pid = backendPid();
                try {
                    T result = first.get();
                    holder.complete(pid);
                    awaitRelease(release);
                    return result;
                } catch (RuntimeException | Error failure) {
                    holder.completeExceptionally(failure);
                    throw failure;
                }
            }));
            try {
                int holderPid = holder.get(10, SECONDS);
                var two = executor.submit((Callable<T>) () -> transaction.execute(status -> {
                    waiter.complete(backendPid());
                    return second.get();
                }));
                awaitUserLock(holderPid, waiter.get(10, SECONDS), two);
                release.countDown();
                return new ConcurrentResults<>(one.get(10, SECONDS), two.get(10, SECONDS));
            } finally {
                release.countDown();
            }
        }
    }

    private void awaitUserLock(int holder, int waiter, Future<?> operation) throws Exception {
        long deadline = System.nanoTime() + SECONDS.toNanos(5);
        do {
            if (Boolean.TRUE.equals(jdbc.queryForObject("""
                    SELECT EXISTS (
                        SELECT 1 FROM pg_stat_activity
                        WHERE pid = ? AND ? = ANY(pg_blocking_pids(pid)) AND query ILIKE '%from users %'
                    )
                    """, Boolean.class, waiter, holder))) {
                return;
            }
            if (operation.isDone()) {
                operation.get();
                throw new AssertionError("Submission completed before PostgreSQL reported a user row lock");
            }
            MILLISECONDS.sleep(25);
        } while (System.nanoTime() < deadline);
        throw new AssertionError("PostgreSQL did not report waiting for the user row lock");
    }

    private int backendPid() {
        return jdbc.queryForObject("SELECT pg_backend_pid()", Integer.class);
    }

    private static void awaitRelease(CountDownLatch release) {
        try {
            assertThat(release.await(30, SECONDS)).isTrue();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError(interrupted);
        }
    }

    private record ConcurrentResults<T>(T first, T second) {
    }

    private record Fixture(long course, long firstLesson, long sqlTask, long javaTask, long lastTask) {
    }
}
