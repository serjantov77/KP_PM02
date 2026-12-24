package com.educationplatform.controller.student;

import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.educationplatform.dto.ContentDtos.*;
import com.educationplatform.dto.TrainerDtos.Submission;
import com.educationplatform.security.AuthenticatedUser;
import com.educationplatform.service.ContentService;
import com.educationplatform.service.TrainerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/student")
public class StudentPages {
    private static final String LESSON = "/courses/{courseId}/lessons/{lessonId}";
    private static final String TASK = LESSON + "/tasks/{taskId}";
    private final ContentService content;
    private final TrainerService trainer;

    public StudentPages(ContentService content, TrainerService trainer) {
        this.content = content;
        this.trainer = trainer;
    }

    @GetMapping
    String overview(@AuthenticationPrincipal AuthenticatedUser user, Model m) {
        var courses = content.studentCourses(0, 2);
        m.addAttribute("courses", courses).addAttribute("history", trainer.history(user.id(), null, 0, 3));
        if (!courses.items().isEmpty()) {
            var first = courses.items().getFirst();
            var progress = trainer.courseProgress(user.id(), first.id());
            m.addAttribute("first", first).addAttribute("progress", progress);
            String link = "/student/courses/" + first.id();
            m.addAttribute("next", progress.lessons().stream().filter(l -> !l.completed())
                    .map(l -> link + "/lessons/" + l.lessonId()).findFirst().orElse(link));
        }
        return "student/overview";
    }

    @GetMapping("/profile")
    String profile() {
        return "student/profile";
    }

    @GetMapping({"/courses", "/progress"})
    String catalog(@RequestParam(defaultValue = "0") int page, Model m) {
        m.addAttribute("courses", content.studentCourses(page, 12));
        return "student/catalog";
    }

    @GetMapping({"/courses/{id}", "/courses/{id}/progress"})
    String course(@PathVariable long id, @AuthenticationPrincipal AuthenticatedUser user, Model m) {
        m.addAttribute("course", content.studentCourse(id));
        var progress = trainer.courseProgress(user.id(), id);
        m.addAttribute("progress", progress).addAttribute("finished", progress.lessons().stream()
                .filter(p -> p.completed()).map(p -> p.lessonId()).toList());
        return "student/course";
    }

    private StudentLesson lesson(long courseId, long lessonId) {
        StudentLesson lesson = content.studentLesson(lessonId);
        if (lesson.courseId() != courseId) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return lesson;
    }

    @GetMapping(LESSON)
    String theory(@PathVariable long courseId, @PathVariable long lessonId, Model m) {
        StudentLesson lesson = lesson(courseId, lessonId);
        m.addAttribute("lesson", lesson).addAttribute("theory", LessonMarkup.render(lesson.theoryText()));
        return "student/lesson";
    }

    private StudentTask task(long courseId, long lessonId, long taskId) {
        return lesson(courseId, lessonId).tasks().stream().filter(t -> t.id() == taskId).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping(TASK)
    String workspace(@PathVariable long courseId, @PathVariable long lessonId, @PathVariable long taskId,
                     @AuthenticationPrincipal AuthenticatedUser user, Model m) {
        m.addAttribute("task", task(courseId, lessonId, taskId))
                .addAttribute("key", UUID.randomUUID().toString())
                .addAttribute("history", trainer.history(user.id(), taskId, 0, 5));
        return "student/trainer";
    }

    @PostMapping(TASK)
    String submit(@PathVariable long courseId, @PathVariable long lessonId, @PathVariable long taskId,
                  @AuthenticationPrincipal AuthenticatedUser user, @Valid Submission submission,
                  @RequestParam UUID key, RedirectAttributes flash) {
        task(courseId, lessonId, taskId);
        var result = trainer.submit(user.id(), taskId, submission.submittedCode(), key.toString());
        flash.addFlashAttribute("result", result).addFlashAttribute("code", submission.submittedCode());
        return "redirect:/student" + TASK;
    }

    @GetMapping("/attempts")
    String history(@AuthenticationPrincipal AuthenticatedUser user, @RequestParam(required = false) Long taskId,
                   @RequestParam(defaultValue = "0") int page, Model m) {
        if (taskId != null && taskId < 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        m.addAttribute("history", trainer.history(user.id(), taskId, page, 12)).addAttribute("filter", taskId);
        return "student/history";
    }
}
