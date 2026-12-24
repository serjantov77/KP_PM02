package com.educationplatform.security;


import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import com.educationplatform.repository.StudentAnalyticsRepository.Activity;
import com.educationplatform.controller.api.AdminAnalyticsController;
import com.educationplatform.dto.AnalyticsDtos.*;
import com.educationplatform.service.StudentAnalyticsService;
import java.util.Map;
import java.util.Optional;

import com.educationplatform.controller.api.AdminContentController;
import com.educationplatform.controller.api.StudentContentController;
import com.educationplatform.service.ContentService;
import com.educationplatform.service.AccountService;
import com.educationplatform.controller.api.AuthController;
import com.educationplatform.entity.User;
import com.educationplatform.repository.UserRepository;
import com.educationplatform.entity.UserRole;
import com.educationplatform.exception.ApiError;
import com.educationplatform.exception.ApiException;
import com.educationplatform.controller.api.TrainerController;
import com.educationplatform.dto.TrainerDtos.CourseProgress;
import com.educationplatform.dto.TrainerDtos.HistoryItem;
import com.educationplatform.dto.TrainerDtos.HistoryPage;
import com.educationplatform.dto.TrainerDtos.SubmissionResult;
import com.educationplatform.dto.TrainerDtos.Verdict;
import com.educationplatform.service.TrainerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest({AdminAnalyticsController.class, TrainerController.class, AuthController.class, AdminContentController.class, StudentContentController.class})
@Import({SecurityConfiguration.class, SecurityErrors.class, AccountService.class})
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class,
        SpringDocWebMvcConfiguration.class})
class TrainerMvcTest {
    private static final String SUBMIT = "/api/v1/tasks/7/attempts";
    private static final String HISTORY = "/api/v1/me/attempts";
    private static final String PROGRESS = "/api/v1/me/courses/9/progress";
    private static final String KEY = "12345678-abcd-1234-abcd-123456789abc";
    private static final String PASSWORD = "test-password";
    private static final Instant TIME = Instant.parse("2026-01-02T03:04:05Z");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @MockitoBean private TrainerService trainer;
    @MockitoBean private StudentAnalyticsService analytics;
    @MockitoBean private ContentService contentService;
    @MockitoBean private UserRepository users;

    @Test
    void submitUsesBasicPrincipalAndReturnsSafeCreatedDto() throws Exception {
        var student = login(11, UserRole.STUDENT);
        when(trainer.submit(11, 7, "SELECT 1", KEY))
                .thenReturn(new SubmissionResult(12L, 7L, Verdict.ACCEPTED, TIME, "Совпало."));
        mvc.perform(post(SUBMIT).with(student).with(issuedCsrf(true)).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"submittedCode":"SELECT 1","userId":99,"isCorrect":false}
                                """))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.taskId").value(7)).andExpect(jsonPath("$.verdict").value("ACCEPTED"))
                .andExpect(jsonPath("$.submittedAt").value(TIME.toString()))
                .andExpect(jsonPath("$.feedback").exists()).andExpect(jsonPath("$.referenceAnswer").doesNotExist())
                .andExpect(jsonPath("$.submittedCode").doesNotExist());
        verify(trainer).submit(11, 7, "SELECT 1", KEY);
    }

    @Test
    void allRoutesRequireLoginAndStudentRoleAndSubmissionRequiresCsrf() throws Exception {
        var admin = login(22, UserRole.ADMIN);
        var student = login(11, UserRole.STUDENT);
        mvc.perform(get(HISTORY)).andExpect(status().isUnauthorized());
        mvc.perform(get(PROGRESS)).andExpect(status().isUnauthorized());
        mvc.perform(post(SUBMIT).with(issuedCsrf(true))).andExpect(status().isUnauthorized());
        mvc.perform(get(HISTORY).with(admin)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(get(PROGRESS).with(admin)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(post(SUBMIT).with(admin).with(issuedCsrf(true))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(post(SUBMIT).with(student)).andExpect(status().isForbidden());
        mvc.perform(post(SUBMIT).with(student).with(issuedCsrf(false))).andExpect(status().isForbidden());
        verifyNoInteractions(trainer);
    }

    @Test
    void historyAndProgressUseOnlyTheAuthenticatedAccount() throws Exception {
        var owner = login(11, UserRole.STUDENT);
        var other = login(22, UserRole.STUDENT);
        when(trainer.history(11, 7L, 1, 5)).thenReturn(new HistoryPage(
                List.of(new HistoryItem(12L, 7L, 9L, 8L, Verdict.INCORRECT, TIME, "  own code  ")), 1, 5, 6));
        when(trainer.history(22, null, 0, 20)).thenReturn(new HistoryPage(List.of(), 0, 20, 0));
        when(trainer.courseProgress(22, 9)).thenReturn(new CourseProgress(9L, 2, 0, 0, List.of()));
        mvc.perform(get(HISTORY).with(owner).param("userId", "22").param("page", "1")
                        .param("size", "5").param("taskId", "7"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].submittedCode").value("  own code  "))
                .andExpect(jsonPath("$.items[0].courseId").value(9))
                .andExpect(jsonPath("$.items[0].lessonId").value(8))
                .andExpect(jsonPath("$.items[0].referenceAnswer").doesNotExist());
        mvc.perform(get(HISTORY).with(other).param("userId", "11"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(get(PROGRESS).with(other).param("userId", "11"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.percent").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"submittedCode\":null}", "{\"submittedCode\":42}",
            "{\"submittedCode\":{}}", "{\"submittedCode\":\"a\\u0000b\"}", "{\"submittedCode\":\"\\uD800\"}"})
    void rejectsMalformedCodeBeforeDelegating(String body) throws Exception {
        mvc.perform(post(SUBMIT).with(login(11, UserRole.STUDENT)).with(issuedCsrf(true))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(trainer);
    }

    @Test
    void validatesUnicodeLengthAndQueryBounds() throws Exception {
        var student = login(11, UserRole.STUDENT);
        String boundary = "😀".repeat(10_000);
        when(trainer.submit(11, 7, boundary, null))
                .thenReturn(new SubmissionResult(12L, 7L, Verdict.INCORRECT, TIME, "Различается."));
        mvc.perform(post(SUBMIT).with(student).with(issuedCsrf(true)).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("submittedCode", boundary))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.verdict").value("INCORRECT"));
        mvc.perform(post(SUBMIT).with(student).with(issuedCsrf(true)).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("submittedCode", boundary + "x"))))
                .andExpect(status().isBadRequest());
        mvc.perform(get(HISTORY).with(student).param("page", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get(HISTORY).with(student).param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get(HISTORY).with(student).param("taskId", "0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/me/courses/0/progress").with(student)).andExpect(status().isBadRequest());
    }

    @Test
    void mapsTheRealHistoryOffsetGuardToBadRequest() throws Exception {
        doCallRealMethod().when(trainer).history(11, 7L, 1073741824, 2);
        mvc.perform(get(HISTORY).with(login(11, UserRole.STUDENT)).param("taskId", "7")
                        .param("page", "1073741824").param("size", "2"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("INVALID_PAGE_OFFSET"));
    }

    @ParameterizedTest
    @ValueSource(strings = {" {}", " 42", " #"})
    void rejectsTokensAfterTheSubmissionObjectBeforeCallingTrainer(String trailing) throws Exception {
        mvc.perform(post(SUBMIT).with(login(11, UserRole.STUDENT)).with(issuedCsrf(true))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"submittedCode\":\"SELECT 1\"}" + trailing))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(trainer);
    }

    @Test
    void mapsMissingContentAndKeyConflictToStructuredErrors() throws Exception {
        var student = login(11, UserRole.STUDENT);
        when(trainer.courseProgress(11, 9)).thenThrow(new ApiException(
                new ApiError(HttpStatus.NOT_FOUND, "CONTENT_NOT_FOUND", "Материал не найден.")));
        when(trainer.submit(11, 7, "another", KEY)).thenThrow(new ApiException(
                new ApiError(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT", "Ключ уже использован.")));
        when(trainer.submit(11, 7, " ", null)).thenThrow(new ApiException(
                new ApiError(HttpStatus.BAD_REQUEST, "EMPTY_SUBMISSION", "Введите решение.")));
        when(trainer.submit(11, 7, "hidden", null)).thenThrow(new ApiException(
                new ApiError(HttpStatus.NOT_FOUND, "CONTENT_NOT_FOUND", "Материал не найден.")));
        mvc.perform(get(PROGRESS).with(student)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CONTENT_NOT_FOUND"));
        mvc.perform(post(SUBMIT).with(student).with(issuedCsrf(true)).header("Idempotency-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"submittedCode\":\"another\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
        mvc.perform(post(SUBMIT).with(student).with(issuedCsrf(true))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"submittedCode\":\" \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("EMPTY_SUBMISSION"));
        mvc.perform(post(SUBMIT).with(student).with(issuedCsrf(true))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"submittedCode\":\"hidden\"}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CONTENT_NOT_FOUND"));
    }

    @Test
    void rejectsOversizeBodyBeforeDelegating() throws Exception {
        mvc.perform(post(SUBMIT).with(login(11, UserRole.STUDENT)).with(issuedCsrf(true))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(" ".repeat(256 * 1024) + "{\"submittedCode\":\"x\"}"))
                .andExpect(status().is(413)).andExpect(jsonPath("$.status").value(413));
        verifyNoInteractions(trainer);
    }

    @Test
    void returnsOnlyGenericErrorFieldsForAnUnexpectedFailure() throws Exception {
        when(trainer.submit(11, 7, "SELECT 1", null)).thenThrow(new IllegalStateException(
                "SQLSTATE=23505, table=tasks, constraint=fixture, referenceAnswer=hidden",
                new RuntimeException("password=fixture-secret")));
        mvc.perform(post(SUBMIT).with(login(11, UserRole.STUDENT)).with(issuedCsrf(true))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"submittedCode\":\"SELECT 1\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"status":500,"code":"INTERNAL_ERROR","message":"Произошла внутренняя ошибка."}
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void preservesTheMvcUnsupportedMediaTypeResponse() throws Exception {
        mvc.perform(post(SUBMIT).with(login(11, UserRole.STUDENT)).with(issuedCsrf(true))
                        .contentType(MediaType.TEXT_PLAIN).content("SELECT 1"))
                .andExpect(status().isUnsupportedMediaType());
        verifyNoInteractions(trainer);
    }

    @Test
    void generatesThreeOpenApiOperationsWithHeadersAndNoReferenceFields() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/tasks/{taskId}/attempts'].post.parameters[*].name",
                        hasItems("Idempotency-Key", "X-XSRF-TOKEN")))
                .andExpect(jsonPath("$.paths['/api/v1/tasks/{taskId}/attempts'].post.security[0].basicAuth").exists())
                .andExpect(jsonPath("$.paths['/api/v1/tasks/{taskId}/attempts'].post.description", allOf(
                        containsString("без исполнения и компиляции"), containsString("CRLF и одиночный CR"),
                        containsString("LF"), containsString("strip()"), containsString("Внутренние пробелы"),
                        containsString("регистр, комментарии и пунктуация"), containsString("ACCEPTED"),
                        containsString("INCORRECT"), containsString("семантически эквивалентны"))))
                .andExpect(jsonPath("$.paths['/api/v1/tasks/{taskId}/attempts'].post.responses['500']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me/attempts'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me/courses/{courseId}/progress'].get").exists())
                .andExpect(jsonPath("$.components.schemas.Submission.properties.submittedCode").exists())
                .andExpect(jsonPath("$.components.schemas.SubmissionResult.properties.referenceAnswer").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.HistoryItem.properties.referenceAnswer").doesNotExist());
    }

    @Test
    void generatesOneOpenApiDocumentForAllThreeModules() throws Exception {
        var document = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/auth/register'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/admin/courses/{id}/publish'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/lessons/{lessonId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me/attempts'].get").exists())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"))
                .andExpect(jsonPath("$.components.schemas.UserResponse.properties.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.StudentTask.properties.referenceAnswer").doesNotExist())
                .andReturn();
        var paths = json.readTree(document.getResponse().getContentAsByteArray()).path("paths");
        assertThat(paths.properties().stream().mapToInt(path -> path.getValue().size()).sum()).isEqualTo(24);
        for (String path : List.of(ANALYTICS, ANALYTICS + "/{studentId}/courses")) {
            assertThat(paths.path(path).path("get").path("responses").has("200")).isTrue();
        }
    }

    private static final String ANALYTICS = "/api/v1/admin/analytics/students";

    @Test
    void analyticsRequiresAdmin() throws Exception {
        var student = login(11, UserRole.STUDENT);
        var admin = login(12, UserRole.ADMIN);
        for (String path : List.of(ANALYTICS, ANALYTICS + "/11/courses")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).with(student)).andExpect(status().isForbidden());
            mvc.perform(get(path).with(admin).param("size", "101")).andExpect(status().isBadRequest());
            mvc.perform(get(path).with(admin).param("page", "-1")).andExpect(status().isBadRequest());
        }
        mvc.perform(get(ANALYTICS + "/0/courses").with(admin)).andExpect(status().isBadRequest());
        verifyNoInteractions(analytics);
    }

    @Test
    void adminGetsOnlyAnalyticsFields() throws Exception {
        var admin = login(12, UserRole.ADMIN);
        when(analytics.students(0, 20, null, null, Activity.ALL)).thenReturn(new StudentResults(new Summary(1, 1, 0),
                List.of(new StudentResult(11, "alice", "Иван Иванов", 2, 1, 0)), 0, 20, 1));
        when(analytics.courses(11, 1, 12)).thenReturn(new CourseResults(11, List.of(
                new CourseResult(4, "SQL", 2, 1, 1, 3, 33, 1, 2, 50)), 1, 12, 13));
        mvc.perform(get(ANALYTICS).with(admin)).andExpect(status().isOk())
                .andExpect(content().json("""
                    {"summary":{"studentsTotal":1,"studentsWithAttempts":1,"courseCompletions":0},
                     "items":[{"studentId":11,"login":"alice","fullName":"Иван Иванов","correctAttempts":2,"incorrectAttempts":1,"completedCourses":0}],
                     "page":0,"size":20,"totalElements":1}
                    """, org.springframework.test.json.JsonCompareMode.STRICT));
        mvc.perform(get(ANALYTICS + "/11/courses?page=1&size=12").with(admin)).andExpect(status().isOk())
                .andExpect(content().json("""
                    {"studentId":11,"items":[{"courseId":4,"title":"SQL","correctAttempts":2,"incorrectAttempts":1,
                     "solvedTasks":1,"totalTasks":3,"taskPercent":33,"completedLessons":1,"totalLessons":2,
                     "lessonPercent":50}],"page":1,"size":12,"totalElements":13}
                    """, org.springframework.test.json.JsonCompareMode.STRICT));
    }

    @Test
    void analyticsValidatesSelectorsAndNormalizesExactLogin() throws Exception {
        var admin = login(12, UserRole.ADMIN);
        for (String value : List.of("1abc", "%%%", "a@", " ")) {
            mvc.perform(get(ANALYTICS).with(admin).header("X-Student-Search", value))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get(ANALYTICS).with(admin).param("studentId", "7")
                .header("X-Student-Search", "alice")).andExpect(status().isBadRequest());
        mvc.perform(get(ANALYTICS).with(admin).param("studentId", "0")).andExpect(status().isBadRequest());
        mvc.perform(get(ANALYTICS).with(admin).param("activity", "UNKNOWN")).andExpect(status().isBadRequest());
        verifyNoInteractions(analytics);
        when(analytics.students(0, 20, null, "alice_1", Activity.COMPLETED))
                .thenReturn(new StudentResults(new Summary(3, 1, 0), List.of(), 0, 20, 0));
        for (String value : List.of(" ALICE_1 ", "alice_1")) {
            mvc.perform(get(ANALYTICS).with(admin).header("X-Student-Search", value).param("activity", "COMPLETED"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0))
                    .andExpect(jsonPath("$.summary.studentsTotal").value(3));
        }
    }

    private RequestPostProcessor login(long id, UserRole role) {
        String login = "trainer-" + id + "";
        var user = new User(login, "Иван Иванов", new BCryptPasswordEncoder(4).encode(PASSWORD), role);
        ReflectionTestUtils.setField(user, "id", id);
        when(users.findByLogin(login)).thenReturn(Optional.of(user));
        return httpBasic(login, PASSWORD);
    }

    private RequestPostProcessor issuedCsrf(boolean valid) throws Exception {
        var response = mvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
                .andReturn().getResponse();
        String token = json.readTree(response.getContentAsByteArray()).get("token").asText();
        return request -> {
            request.setCookies(response.getCookie("XSRF-TOKEN"));
            request.addHeader("X-XSRF-TOKEN", valid ? token : "invalid");
            return request;
        };
    }
}
