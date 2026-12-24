package com.educationplatform.security;


import static com.educationplatform.entity.CourseStatus.DRAFT;
import static com.educationplatform.entity.CourseStatus.PUBLISHED;
import static com.educationplatform.entity.TaskDifficulty.EASY;
import static com.educationplatform.entity.TaskLanguage.SQL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.educationplatform.controller.api.AdminContentController;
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
import com.educationplatform.controller.api.StudentContentController;
import com.educationplatform.service.ContentService;
import com.educationplatform.service.AccountService;
import com.educationplatform.repository.UserRepository;
import com.educationplatform.exception.ApiError;
import com.educationplatform.exception.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest({AdminContentController.class, StudentContentController.class})
@Import({SecurityConfiguration.class, SecurityErrors.class, AccountService.class})
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class,
        SpringDocWebMvcConfiguration.class})
class ContentMvcTest {

    private static final String ADMIN_COURSES = "/api/v1/admin/courses";
    private static final String LESSONS = ADMIN_COURSES + "/10/lessons";
    private static final String TASKS = "/api/v1/admin/lessons/20/tasks";
    private static final String COURSE_BODY = """
            {"title":"Название","description":"Описание","status":"PUBLISHED","id":9}
            """;
    private static final String LESSON_BODY = """
            {"title":"Урок","orderNum":1,"theoryText":"","courseId":99}
            """;
    private static final String TASK_BODY = """
            {"orderNum":1,"language":"SQL","description":"Условие","difficulty":"EASY","referenceAnswer":"SELECT 1","lessonId":99}
            """;
    private static final AdminCourse DRAFT_COURSE = new AdminCourse(10L, "Название", "Описание", DRAFT);
    private static final AdminLesson ADMIN_LESSON = new AdminLesson(20L, 10L, "Урок", 1, "");
    private static final AdminTask ADMIN_TASK = new AdminTask(30L, 20L, 1, SQL, "Условие", EASY, "SELECT 1");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @MockitoBean private ContentService service;
    @MockitoBean private UserRepository users;

    @Test
    void adminCanListAndReadCoursesWithDefaultAndExplicitPagination() throws Exception {
        when(service.adminCourses(0, 20)).thenReturn(new PageResponse<>(List.of(DRAFT_COURSE), 0, 20, 1));
        when(service.adminCourses(1, 2)).thenReturn(new PageResponse<>(List.of(DRAFT_COURSE), 1, 2, 3));
        when(service.adminCourse(10)).thenReturn(DRAFT_COURSE);
        mvc.perform(admin(get(ADMIN_COURSES))).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].status").value("DRAFT"))
                .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(20));
        mvc.perform(admin(get(ADMIN_COURSES).param("page", "1").param("size", "2")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(3));
        mvc.perform(admin(get(ADMIN_COURSES + "/10"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    void adminCanCreateAndUpdateCourseWithoutAssigningIdOrStatus() throws Exception {
        CourseRequest expected = new CourseRequest("Название", "Описание");
        when(service.createCourse(expected)).thenReturn(DRAFT_COURSE);
        when(service.updateCourse(10, expected)).thenReturn(DRAFT_COURSE);
        mvc.perform(admin(json(post(ADMIN_COURSES), COURSE_BODY)).with(csrf())).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT")).andExpect(jsonPath("$.id").value(10));
        mvc.perform(admin(json(put(ADMIN_COURSES + "/10"), COURSE_BODY)).with(csrf()))
                .andExpect(status().isOk());
        verify(service).updateCourse(10, expected);
    }

    @Test
    void adminCanCreateReadAndUpdateLessonsAndTasksUsingServerParentIds() throws Exception {
        LessonRequest lesson = new LessonRequest("Урок", 1, "");
        TaskRequest task = new TaskRequest(1, SQL, "Условие", EASY, "SELECT 1");
        when(service.createLesson(10, lesson)).thenReturn(ADMIN_LESSON);
        when(service.adminLessons(10)).thenReturn(List.of(ADMIN_LESSON));
        when(service.adminLesson(20)).thenReturn(ADMIN_LESSON);
        when(service.updateLesson(20, lesson)).thenReturn(ADMIN_LESSON);
        when(service.createTask(20, task)).thenReturn(ADMIN_TASK);
        when(service.adminTasks(20)).thenReturn(List.of(ADMIN_TASK));
        when(service.adminTask(30)).thenReturn(ADMIN_TASK);
        when(service.updateTask(30, task)).thenReturn(ADMIN_TASK);

        mvc.perform(admin(json(post(LESSONS), LESSON_BODY)).with(csrf())).andExpect(status().isCreated())
                .andExpect(jsonPath("$.courseId").value(10));
        mvc.perform(admin(get(LESSONS))).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(20));
        mvc.perform(admin(get("/api/v1/admin/lessons/20"))).andExpect(status().isOk());
        mvc.perform(admin(json(put("/api/v1/admin/lessons/20"), LESSON_BODY)).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.courseId").value(10));
        mvc.perform(admin(json(post(TASKS), TASK_BODY)).with(csrf())).andExpect(status().isCreated())
                .andExpect(jsonPath("$.lessonId").value(20));
        mvc.perform(admin(get(TASKS))).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(30));
        mvc.perform(admin(get("/api/v1/admin/tasks/30"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.referenceAnswer").value("SELECT 1"));
        mvc.perform(admin(json(put("/api/v1/admin/tasks/30"), TASK_BODY)).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lessonId").value(20));
    }

    @Test
    void adminCanPublishAndStudentGetsOnlyPublicDtos() throws Exception {
        when(service.publishCourse(10)).thenReturn(new AdminCourse(10L, "Название", "Описание", PUBLISHED));
        when(service.studentCourses(0, 20))
                .thenReturn(new PageResponse<>(List.of(new StudentCourse(10L, "Название", "Описание")), 0, 20, 1));
        when(service.studentCourse(10)).thenReturn(new StudentCourseDetails(10L, "Название", "Описание",
                List.of(new LessonSummary(20L, "Урок", 1))));
        when(service.studentLesson(20)).thenReturn(new StudentLesson(20L, 10L, "Урок", 1, "Теория",
                List.of(new StudentTask(30L, 20L, 1, SQL, "Условие", EASY))));
        mvc.perform(admin(post(ADMIN_COURSES + "/10/publish")).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"));
        mvc.perform(get("/api/v1/courses").with(user("student").roles("STUDENT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].status").doesNotExist());
        mvc.perform(get("/api/v1/courses/10").with(user("student").roles("STUDENT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lessons[0].orderNum").value(1));
        mvc.perform(get("/api/v1/lessons/20").with(user("student").roles("STUDENT"))).andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id":20,"courseId":10,"title":"Урок","orderNum":1,"theoryText":"Теория",
                         "tasks":[{"id":30,"lessonId":20,"orderNum":1,"language":"SQL","description":"Условие","difficulty":"EASY"}]}
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void missingAndHiddenResourcesUseTheSameErrorAndIncompletePublicationReturnsConflict() throws Exception {
        ApiException notFound = apiError(HttpStatus.NOT_FOUND, "CONTENT_NOT_FOUND");
        when(service.adminCourse(10)).thenThrow(notFound);
        when(service.studentCourse(10)).thenThrow(notFound);
        when(service.studentCourse(999)).thenThrow(notFound);
        when(service.publishCourse(10)).thenThrow(apiError(HttpStatus.CONFLICT, "COURSE_INCOMPLETE"));
        mvc.perform(admin(get(ADMIN_COURSES + "/10"))).andExpect(status().isNotFound());
        String hidden = mvc.perform(get("/api/v1/courses/10").with(user("student").roles("STUDENT")))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        mvc.perform(get("/api/v1/courses/999").with(user("student").roles("STUDENT")))
                .andExpect(status().isNotFound()).andExpect(content().string(hidden));
        mvc.perform(admin(post(ADMIN_COURSES + "/10/publish")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COURSE_INCOMPLETE"));
    }

    @Test
    void translatesBothUniqueConstraintsWithoutExposingDatabaseDetails() throws Exception {
        when(service.createLesson(eq(10L), any(LessonRequest.class))).thenThrow(unique("uq_lessons_course_order"));
        when(service.updateLesson(eq(20L), any(LessonRequest.class))).thenThrow(unique("uq_lessons_course_order"));
        when(service.createTask(eq(20L), any(TaskRequest.class))).thenThrow(unique("uq_tasks_lesson_order"));
        when(service.updateTask(eq(30L), any(TaskRequest.class))).thenThrow(unique("uq_tasks_lesson_order"));
        expectOrderConflict(post(LESSONS), LESSON_BODY);
        expectOrderConflict(put("/api/v1/admin/lessons/20"), LESSON_BODY);
        expectOrderConflict(post(TASKS), TASK_BODY);
        expectOrderConflict(put("/api/v1/admin/tasks/30"), TASK_BODY);
    }

    @Test
    void doesNotTranslateAnUnrelatedConstraintIntoOrderConflict() throws Exception {
        DataIntegrityViolationException failure = unique("uq_other_constraint");
        when(service.createLesson(eq(10L), any(LessonRequest.class))).thenThrow(failure);
        mvc.perform(admin(json(post(LESSONS), LESSON_BODY)).with(csrf()))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"status":500,"code":"INTERNAL_ERROR","message":"Произошла внутренняя ошибка."}
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void rejectsTokensAfterTheCourseObjectWithoutWritingContent() throws Exception {
        mvc.perform(admin(json(post(ADMIN_COURSES), COURSE_BODY + "{}")).with(csrf()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(service);
    }

    @Test
    void returnsBadRequestForOverflowingCourseOffsetsOnBothRoutes() throws Exception {
        doCallRealMethod().when(service).adminCourses(1073741824, 2);
        doCallRealMethod().when(service).studentCourses(1073741824, 2);
        mvc.perform(admin(get(ADMIN_COURSES)).param("page", "1073741824").param("size", "2"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PAGE_OFFSET"));
        mvc.perform(get("/api/v1/courses").with(user("student").roles("STUDENT"))
                        .param("page", "1073741824").param("size", "2"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PAGE_OFFSET"));
    }

    @Test
    void rejectsUnpairedUnicodeSurrogateBeforeWritingContent() throws Exception {
        String body = "{\"title\":\"Text\\uD800\",\"description\":\"Description\"}";
        mvc.perform(admin(json(post(ADMIN_COURSES), body)).with(csrf()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.title").exists());
        verifyNoInteractions(service);
    }

    @Test
    void enforcesRolesAndCsrfWithoutInvokingServices() throws Exception {
        mvc.perform(get(ADMIN_COURSES)).andExpect(status().isUnauthorized());
        mvc.perform(get(ADMIN_COURSES).with(user("student").roles("STUDENT")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        for (String path : List.of("/api/v1/courses", "/api/v1/courses/1", "/api/v1/lessons/1")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(admin(get(path))).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
        mvc.perform(admin(json(post(ADMIN_COURSES), COURSE_BODY))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVALID_CSRF_TOKEN"));
        mvc.perform(admin(json(put(ADMIN_COURSES + "/10"), COURSE_BODY)).with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVALID_CSRF_TOKEN"));
        verifyNoInteractions(service);
    }

    @Test
    void returnsStructuredErrorsForParametersAndBodyConstraints() throws Exception {
        mvc.perform(admin(get(ADMIN_COURSES).param("page", "-1").param("size", "101")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.page").exists())
                .andExpect(jsonPath("$.fieldErrors.size").exists());
        mvc.perform(admin(get(ADMIN_COURSES + "/0"))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.id").exists());
        mvc.perform(admin(get(ADMIN_COURSES + "/oops"))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.id").exists());
        String oversizedCourseTitle = json.writeValueAsString(Map.of("title", "x".repeat(161), "description", ""));
        mvc.perform(admin(json(put(ADMIN_COURSES + "/10"), oversizedCourseTitle)).with(csrf()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.description").exists());
        String oversizedLessonTheory = json.writeValueAsString(Map.of("title", "Урок", "orderNum", 0,
                "theoryText", "x".repeat(20001)));
        mvc.perform(admin(json(post(LESSONS), oversizedLessonTheory)).with(csrf()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.theoryText").exists())
                .andExpect(jsonPath("$.fieldErrors.orderNum").exists());
        mvc.perform(admin(json(post(ADMIN_COURSES), """
                {"title":12345,"description":"Описание"}
                """)).with(csrf()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(service);
    }

    @ParameterizedTest(name = "{0} and {1}: {3}")
    @MethodSource("textFields")
    void rejectsNulBeforeCallingTheServiceOnCreateAndUpdate(String createPath, String updatePath,
                                                             String body, String property) throws Exception {
        ObjectNode invalid = (ObjectNode) json.readTree(body);
        invalid.put(property, "до\0после");
        for (MockHttpServletRequestBuilder request : List.of(post(createPath), put(updatePath))) {
            mvc.perform(admin(json(request, invalid.toString())).with(csrf()))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.fieldErrors." + property).value("Строка не должна содержать символ NUL."));
        }
        verifyNoInteractions(service);
    }

    @Test
    void acceptsSupplementaryCharactersUpToTheUnicodeLimitAndRejectsOneMore() throws Exception {
        String title = "а".repeat(157) + "😀𝄞𐍈";
        ObjectNode body = (ObjectNode) json.readTree(COURSE_BODY);
        body.put("title", title);
        when(service.createCourse(new CourseRequest(title, "Описание")))
                .thenReturn(new AdminCourse(10L, title, "Описание", DRAFT));
        mvc.perform(admin(json(post(ADMIN_COURSES), body.toString())).with(csrf()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.title").value(title));
        body.put("title", title + "😀");
        mvc.perform(admin(json(post(ADMIN_COURSES), body.toString())).with(csrf()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.title").exists());
        verify(service).createCourse(new CourseRequest(title, "Описание"));
    }

    private static Stream<Arguments> textFields() {
        return Stream.of(
                Arguments.of(ADMIN_COURSES, ADMIN_COURSES + "/10", COURSE_BODY, "title"),
                Arguments.of(ADMIN_COURSES, ADMIN_COURSES + "/10", COURSE_BODY, "description"),
                Arguments.of(LESSONS, "/api/v1/admin/lessons/20", LESSON_BODY, "title"),
                Arguments.of(LESSONS, "/api/v1/admin/lessons/20", LESSON_BODY, "theoryText"),
                Arguments.of(TASKS, "/api/v1/admin/tasks/30", TASK_BODY, "description"),
                Arguments.of(TASKS, "/api/v1/admin/tasks/30", TASK_BODY, "referenceAnswer"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"language\":\"PYTHON\"", "\"language\":0",
            "\"difficulty\":\"EXPERT\"", "\"orderNum\":1.5", "\"orderNum\":\"1\""})
    void rejectsUndeclaredEnumsAndNonIntegerPositions(String badField) throws Exception {
        String key = badField.substring(0, badField.indexOf(':'));
        String body = TASK_BODY.replaceFirst(key + ":[^,}]+", java.util.regex.Matcher.quoteReplacement(badField));
        mvc.perform(admin(json(post(TASKS), body)).with(csrf())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(service);
    }

    @Test
    void rejectsJsonAbove256KibBeforeCallingService() throws Exception {
        mvc.perform(admin(json(post(ADMIN_COURSES), COURSE_BODY + " ".repeat(256 * 1024))).with(csrf()))
                .andExpect(status().isPayloadTooLarge()).andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"));
        verifyNoInteractions(service);
    }

    @Test
    void publishesAllContentOperationsAndOnlyAdminTaskSchemaHasReference() throws Exception {
        byte[] response = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        JsonNode docs = json.readTree(response);
        JsonNode paths = docs.path("paths");
        assertThat(paths.properties().stream().mapToInt(path -> path.getValue().size()).sum()).isEqualTo(16);
        for (Map.Entry<String, JsonNode> path : paths.properties()) {
            for (Map.Entry<String, JsonNode> operation : path.getValue().properties()) {
                JsonNode definition = operation.getValue();
                assertThat(definition.path("security").get(0).has("basicAuth")).isTrue();
                assertThat(definition.path("responses").has("401")).isTrue();
                assertThat(definition.path("responses").has("403")).isTrue();
                boolean creates = operation.getKey().equals("post") && !path.getKey().endsWith("/publish");
                assertThat(definition.path("responses").path(creates ? "201" : "200")
                        .path("content").path("application/json").has("schema")).isTrue();
                if (!operation.getKey().equals("get")) {
                    List<String> parameters = definition.path("parameters").valueStream()
                            .map(parameter -> parameter.path("name").asText()).toList();
                    assertThat(parameters).contains("X-XSRF-TOKEN");
                }
            }
        }
        JsonNode schemas = docs.path("components").path("schemas");
        assertThat(schemas.path("AdminTask").path("properties").has("referenceAnswer")).isTrue();
        assertThat(schemas.path("StudentTask").path("properties").has("referenceAnswer")).isFalse();
        assertMaxLength(schemas, "CourseRequest", "title", 160);
        assertMaxLength(schemas, "CourseRequest", "description", 2000);
        assertMaxLength(schemas, "LessonRequest", "title", 160);
        assertMaxLength(schemas, "LessonRequest", "theoryText", 20000);
        assertMaxLength(schemas, "TaskRequest", "description", 4000);
        assertMaxLength(schemas, "TaskRequest", "referenceAnswer", 10000);
    }

    private void expectOrderConflict(MockHttpServletRequestBuilder request, String body) throws Exception {
        mvc.perform(admin(json(request, body)).with(csrf())).andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("ORDER_CONFLICT"))
                .andExpect(jsonPath("$.message").value("Эта позиция уже занята в родительской коллекции."))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    private static void assertMaxLength(JsonNode schemas, String schema, String field, int maxLength) {
        assertThat(schemas.path(schema).path("properties").path(field).path("maxLength").asInt())
                .isEqualTo(maxLength);
    }

    private static MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder request) {
        return request.with(user("admin").roles("ADMIN"));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static ApiException apiError(HttpStatus status, String code) {
        return new ApiException(new ApiError(status, code, "Ошибка"));
    }

    private static DataIntegrityViolationException unique(String name) {
        return new DataIntegrityViolationException("SQL details",
                new ConstraintViolationException("SQL details", new SQLException("SQL details", "23505"), name));
    }
}
