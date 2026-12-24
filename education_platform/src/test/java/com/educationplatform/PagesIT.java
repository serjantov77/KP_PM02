package com.educationplatform;

import com.educationplatform.dto.ContentDtos.*;
import com.educationplatform.dto.Credentials;
import com.educationplatform.entity.TaskDifficulty;
import com.educationplatform.entity.TaskLanguage;
import com.educationplatform.service.AccountService;
import com.educationplatform.service.ContentService;
import com.educationplatform.service.TrainerService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "content.postgres.it", matches = "true|local")
class PagesIT {
    private static final PostgresTestDatabase DB = new PostgresTestDatabase("content.postgres.it", "pages_it");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        DB.configure(registry);
    }

    @AfterAll
    static void close() {
        DB.close();
    }

    @Autowired MockMvc mvc;
    @Autowired AccountService accounts;
    @Autowired ContentService content;
    @Autowired TrainerService trainer;

    private MockHttpSession login(String name) throws Exception {
        return (MockHttpSession) mvc.perform(post("/login").with(csrf())
                .param("login", name).param("password", "test-1234"))
                .andExpect(redirectedUrl("/")).andReturn().getRequest().getSession(false);
    }

    @Test
    void publicFormAndSessionNeverGrantAdmin() throws Exception {
        mvc.perform(get("/student")).andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(post("/login")).andExpect(status().isForbidden());
        mvc.perform(post("/register")).andExpect(status().isForbidden());
        mvc.perform(post("/register").with(csrf()).param("login", "Ivan").param("role", "ADMIN")
                        .param("fullName", "Иван Петров").param("password", "test-1234"))
                .andExpect(redirectedUrl("/login?registered"));
        var session = login("ivan");
        mvc.perform(get("/student").session(session)).andExpect(content().string(containsString("Иван Петров")));
        mvc.perform(get("/admin/analytics").session(session)).andExpect(status().isForbidden());
        mvc.perform(post("/logout").session(session)).andExpect(status().isForbidden());
        mvc.perform(post("/logout").session(session).with(csrf())).andExpect(redirectedUrl("/login"));
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void analyticsAndContentAreRestrictedToAdmin() throws Exception {
        accounts.ensureDemoAdmin(new Credentials("editor", "Администратор", "test-1234"));
        accounts.register(new Credentials("tester", "Павел Терентьев", "test-1234"));
        var admin = login("editor");
        mvc.perform(get("/student/attempts").session(admin)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/courses/new").session(admin)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/courses/new").session(admin).with(csrf()).param("title","MVC")
                        .param("description","Course")).andExpect(redirectedUrlPattern("/admin/courses/*"));
        mvc.perform(post("/admin/analytics").session(admin).with(csrf()).param("search", "ТеРеН")
                        .param("activity", "WITHOUT_ATTEMPTS"))
                .andExpect(content().string(containsString("Павел Терентьев")));
    }

    @Test
    void lessonEscapesHtmlAndFormReplayCountsOnce() throws Exception {
        var user = accounts.register(new Credentials("runner", "Марк Иванов", "test-1234"));
        var session = login("runner");
        long course = content.createCourse(new CourseRequest("SQL","Practice")).id();
        long lesson = content.createLesson(course, new LessonRequest("Queries",1,
                "## Test\n<script>alert(1)</script>\n\n![image](https://invalid.invalid)")).id();
        long task = content.createTask(lesson, new TaskRequest(1, TaskLanguage.SQL,
                "Constant", TaskDifficulty.EASY, "SELECT 789")).id();
        String path = "/student/courses/" + course + "/lessons/" + lesson;
        mvc.perform(get(path).session(session)).andExpect(status().isNotFound());
        content.publishCourse(course);
        mvc.perform(get(path).session(session)).andExpect(content().string(not(containsString("<script>alert"))))
                .andExpect(content().string(not(containsString("invalid.invalid"))));
        String url = path + "/tasks/" + task;
        mvc.perform(get(url).session(session)).andExpect(content().string(not(containsString("SELECT 789"))));
        mvc.perform(post(url).session(session)).andExpect(status().isForbidden());
        String key = UUID.randomUUID().toString();
        for (int i = 0; i < 2; i++) {
            mvc.perform(post(url).session(session).with(csrf()).param("key",key)
                    .param("submittedCode"," SELECT 789 ")).andExpect(redirectedUrl(url));
        }
        assertThat(trainer.history(user.getId(),task,0,12).totalElements()).isOne();
        assertThat(trainer.courseProgress(user.getId(),course).percent()).isEqualTo(100);
        mvc.perform(get("/student/attempts").session(session)).andExpect(content().string(containsString(url)));
    }
}
