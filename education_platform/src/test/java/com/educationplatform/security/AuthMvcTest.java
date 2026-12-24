package com.educationplatform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;

import com.educationplatform.service.AccountService;
import com.educationplatform.controller.api.AuthController;
import com.educationplatform.entity.User;
import com.educationplatform.repository.UserRepository;
import com.educationplatform.entity.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springdoc.webmvc.ui.SwaggerConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(AuthController.class)
@Import({SecurityConfiguration.class, SecurityErrors.class, AccountService.class})
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class,
        SpringDocWebMvcConfiguration.class, SwaggerConfig.class,
        SwaggerUiConfigProperties.class, SwaggerUiOAuthProperties.class})
class AuthMvcTest {

    private static final String LOGIN = "learner";
    private static final String PASSWORD = "test-password";
    private static final String REGISTER = "/api/v1/auth/register";
    private static final String ME = "/api/v1/auth/me";
    private static final String CSRF = "/api/v1/auth/csrf";
    private static final String REGISTRATION = """
            {"fullName":"Иван Иванов","login":" Learner ","password":"test-password","role":"ADMIN"}
            """;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @MockitoBean
    private UserRepository users;

    @Test
    void publishesSwaggerAndDocumentsAuthContractWithoutExposingPasswordsInResponses() throws Exception {
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/auth/csrf'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/register'].post.parameters[0].name").value("X-XSRF-TOKEN"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/me'].get.security[0].basicAuth").exists())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"))
                .andExpect(jsonPath("$.components.schemas.UserResponse.properties.password").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.UserResponse.properties.passwordHash").doesNotExist());
    }

    @Test
    void registersWithTokenFromEndpointAndReturnsOnlyPublicStudentFields() throws Exception {
        when(users.insertIfLoginAvailable(eq(LOGIN), eq("Иван Иванов"), anyString(), eq("STUDENT"))).thenReturn(1);
        when(users.findByLogin(LOGIN)).thenReturn(Optional.of(account(LOGIN, UserRole.STUDENT, PASSWORD)));

        withToken(REGISTRATION)
                .andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"id":42,"fullName":"Иван Иванов","login":"learner","role":"STUDENT"}
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void rejectsMissingAndInvalidCsrfHeadersBeforeRegistering() throws Exception {
        mvc.perform(registration(REGISTRATION))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVALID_CSRF_TOKEN"));
        MvcResult issued = issueToken();
        Cookie tokenCookie = issued.getResponse().getCookie("XSRF-TOKEN");
        mvc.perform(registration(REGISTRATION).cookie(tokenCookie).header("X-XSRF-TOKEN", "invalid"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVALID_CSRF_TOKEN"));
        mvc.perform(registration(REGISTRATION).header("X-XSRF-TOKEN", token(issued).get("token").asText()))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVALID_CSRF_TOKEN"));
        verifyNoInteractions(users);
    }

    @Test
    void returnsFieldErrorsAndHandlesMalformedJson() throws Exception {
        withToken("""
                {"fullName":"Иван Иванов","login":"!","password":"short"}
                """).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.login").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
        withToken("{").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.trace").doesNotExist());
        withToken("""
                {"fullName":"Иван Иванов","login":"learner","password":12345678}
                """).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(users);
    }

    @Test
    void returnsConflictForDuplicateLogin() throws Exception {
        withToken(REGISTRATION).andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("LOGIN_ALREADY_EXISTS"));
    }

    @Test
    void rejectsTokensAfterTheRegistrationObjectWithoutWritingAnAccount() throws Exception {
        withToken(REGISTRATION + " 42").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(users);
    }

    @Test
    void meChallengesUnauthenticatedAndInvalidBasicCredentials() throws Exception {
        mvc.perform(get(ME)).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE,
                        "Basic realm=\"education-platform\", charset=\"UTF-8\""))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));

        when(users.findByLogin(LOGIN)).thenReturn(Optional.of(account(LOGIN, UserRole.STUDENT, PASSWORD)));
        mvc.perform(get(ME).with(httpBasic(LOGIN, "invalid-password")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void meNormalizesBasicLoginAndReturnsOnlyPublicFields() throws Exception {
        when(users.findByLogin(LOGIN)).thenReturn(Optional.of(account(LOGIN, UserRole.ADMIN, PASSWORD)));

        mvc.perform(get(ME).with(httpBasic(" Learner ", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id":42,"fullName":"Иван Иванов","login":"learner","role":"ADMIN"}
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void doesNotAuthenticatePasswordExtendedBeyond72Bytes() throws Exception {
        String boundary = "a".repeat(72);
        when(users.findByLogin(LOGIN)).thenReturn(Optional.of(account(LOGIN, UserRole.STUDENT, boundary)));

        mvc.perform(get(ME).with(httpBasic(LOGIN, boundary))).andExpect(status().isOk());
        mvc.perform(get(ME).with(httpBasic(LOGIN, boundary + "b"))).andExpect(status().isUnauthorized());
    }

    @Test
    void deniesUnlistedRoutesEvenForAdmin() throws Exception {
        mvc.perform(get("/api/unlisted").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void browserSessionRequiresCsrfAndEndsOnLogout() throws Exception {
        when(users.findByLogin(LOGIN)).thenReturn(Optional.of(account(LOGIN, UserRole.STUDENT, PASSWORD)));
        String login = "/api/v1/auth/login";
        String logout = "/api/v1/auth/logout";
        mvc.perform(post(login).param("login", LOGIN).param("password", PASSWORD))
                .andExpect(status().isForbidden());
        mvc.perform(withBrowserToken(login).param("login", LOGIN).param("password", "incorrect"))
                .andExpect(status().isUnauthorized());
        var result = mvc.perform(withBrowserToken(login).param("login", LOGIN).param("password", PASSWORD))
                .andExpect(status().isNoContent()).andReturn();
        var session = (org.springframework.mock.web.MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mvc.perform(get(ME).session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value(LOGIN));
        mvc.perform(get("/api/v1/admin/courses").session(session)).andExpect(status().isForbidden());
        mvc.perform(post(logout).session(session)).andExpect(status().isForbidden());
        mvc.perform(get(ME).session(session)).andExpect(status().isOk());
        mvc.perform(withBrowserToken(logout).session(session)).andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get(ME).header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized()).andExpect(header().doesNotExist("WWW-Authenticate"));
    }

    private MockHttpServletRequestBuilder withBrowserToken(String path) throws Exception {
        var issued = issueToken();
        return post(path).cookie(issued.getResponse().getCookie("XSRF-TOKEN"))
                .header("X-XSRF-TOKEN", token(issued).get("token").asText());
    }

    private MvcResult issueToken() throws Exception {
        return mvc.perform(get(CSRF)).andExpect(status().isOk())
                .andExpect(cookie().httpOnly("XSRF-TOKEN", true))
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
                .andReturn();
    }

    private JsonNode token(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsByteArray());
    }

    private ResultActions withToken(String body) throws Exception {
        MvcResult issued = issueToken();
        JsonNode response = token(issued);
        Cookie tokenCookie = issued.getResponse().getCookie("XSRF-TOKEN");
        assertThat(response.get("token").asText()).isNotBlank().isNotEqualTo(tokenCookie.getValue());
        return mvc.perform(registration(body).cookie(tokenCookie)
                .header(response.get("headerName").asText(), response.get("token").asText()));
    }

    private MockHttpServletRequestBuilder registration(String body) {
        return post(REGISTER).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private User account(String login, UserRole role, String password) {
        User user = new User(login, "Иван Иванов", new BCryptPasswordEncoder(4).encode(password), role);
        ReflectionTestUtils.setField(user, "id", 42L);
        return user;
    }
}
