package com.educationplatform.controller.admin;

import com.educationplatform.dto.ContentDtos.*;
import com.educationplatform.exception.ApiException;
import jakarta.servlet.http.HttpServletResponse;
import com.educationplatform.entity.CourseStatus;
import com.educationplatform.service.ContentService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/admin")
public class ContentPages {
    private final ContentService content;

    public ContentPages(ContentService content) {
        this.content = content;
    }

    @GetMapping({"", "/courses"})
    String courses(@RequestParam(defaultValue = "0") int page, Model m) {
        boolean home = "/admin".equals(m.getAttribute("path"));
        m.addAttribute("home", home).addAttribute("courses", content.adminCourses(page, home ? 5 : 12));
        return "admin/courses";
    }

    private String form(Model m, String kind, AdminCourse course, Object item, String back) {
        m.addAttribute("kind", kind).addAttribute("item", item).addAttribute("back", back)
                .addAttribute("locked", course != null && course.status() == CourseStatus.PUBLISHED);
        return "admin/form";
    }

    @GetMapping("/courses/new")
    String create(Model m) {
        return form(m, "курс", null, null, "/admin/courses");
    }

    @GetMapping("/courses/{id}")
    String course(@PathVariable long id, Model m) {
        var course = content.adminCourse(id);
        m.addAttribute("lessons", content.adminLessons(id));
        return form(m, "курс", course, course, "/admin/courses");
    }

    @PostMapping("/courses/new")
    String createCourse(@Valid CourseRequest request) {
        return "redirect:/admin/courses/" + content.createCourse(request).id();
    }

    @PostMapping("/courses/{id}")
    String updateCourse(@PathVariable long id, @Valid CourseRequest request) {
        content.updateCourse(id, request);
        return "redirect:/admin/courses/{id}?saved";
    }

    @PostMapping("/courses/{id}/publish")
    String publish(@PathVariable long id, Model m, HttpServletResponse response) {
        try {
            content.publishCourse(id);
        } catch (ApiException ex) {
            if (ex.error().status() != 409) throw ex;
            response.setStatus(409);
            m.addAttribute("problem", ex.getMessage());
            m.addAttribute("path", "/admin/courses/" + id);
            return course(id, m);
        }
        return "redirect:/admin/courses/{id}?published";
    }

    @GetMapping("/courses/{id}/lessons/new")
    String newLesson(@PathVariable long id, Model m) {
        return form(m, "урок", content.adminCourse(id), null, "/admin/courses/" + id);
    }

    @PostMapping("/courses/{id}/lessons/new")
    String createLesson(@PathVariable long id, @Valid LessonRequest request) {
        return "redirect:/admin/lessons/" + content.createLesson(id, request).id();
    }

    @GetMapping("/lessons/{id}")
    String lesson(@PathVariable long id, Model m) {
        var lesson = content.adminLesson(id);
        m.addAttribute("tasks", content.adminTasks(id));
        return form(m, "урок", content.adminCourse(lesson.courseId()), lesson, "/admin/courses/" + lesson.courseId());
    }

    @PostMapping("/lessons/{id}")
    String updateLesson(@PathVariable long id, @Valid LessonRequest request) {
        content.updateLesson(id, request);
        return "redirect:/admin/lessons/{id}?saved";
    }

    @GetMapping("/lessons/{id}/tasks/new")
    String newTask(@PathVariable long id, Model m) {
        return form(m, "задание", content.adminCourse(content.adminLesson(id).courseId()), null, "/admin/lessons/" + id);
    }

    @PostMapping("/lessons/{id}/tasks/new")
    String createTask(@PathVariable long id, @Valid TaskRequest request) {
        return "redirect:/admin/tasks/" + content.createTask(id, request).id();
    }

    @GetMapping("/tasks/{id}")
    String task(@PathVariable long id, Model m) {
        var task = content.adminTask(id);
        var lesson = content.adminLesson(task.lessonId());
        return form(m, "задание", content.adminCourse(lesson.courseId()), task, "/admin/lessons/" + lesson.id());
    }

    @PostMapping("/tasks/{id}")
    String updateTask(@PathVariable long id, @Valid TaskRequest request) {
        content.updateTask(id, request);
        return "redirect:/admin/tasks/{id}?saved";
    }
}
