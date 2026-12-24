package com.educationplatform.controller.admin;

import java.util.Locale;
import com.educationplatform.repository.StudentAnalyticsRepository.Activity;
import com.educationplatform.service.StudentAnalyticsService;
import com.educationplatform.service.TrainerService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/admin/analytics")
public class AnalyticsPages {
    private final StudentAnalyticsService analytics;
    private final TrainerService trainer;

    public AnalyticsPages(StudentAnalyticsService analytics, TrainerService trainer) {
        this.analytics = analytics;
        this.trainer = trainer;
    }

    // POST keeps names out of URL history and access logs.
    @RequestMapping(method = {RequestMethod.GET, RequestMethod.POST})
    String students(@RequestParam(defaultValue = "") String search, @RequestParam(defaultValue = "ALL") Activity activity,
                    @RequestParam(defaultValue = "0") int page, @RequestParam(required = false) Long selected,
                    @RequestParam(defaultValue = "0") int detail, Model m) {
        String term = search.replaceAll("(?U)\\s+", " ").strip().toLowerCase(Locale.ROOT);
        Long id = null;
        if (term.matches("[0-9]{1,18}")) {
            id = Long.valueOf(term);
            term = "";
        } else if (!term.isEmpty() && !term.matches("[a-z][a-z0-9._-]{2,39}|[а-яёa-z '’-]{1,150}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        var students = analytics.students(page, 12, id, term.isEmpty() ? null : term, activity);
        m.addAttribute("students", students).addAttribute("search", search).addAttribute("activity", activity);
        if (selected != null && students.items().stream().anyMatch(s -> selected.equals(s.studentId()))) {
            m.addAttribute("selected", selected).addAttribute("courses", analytics.courses(selected, detail, 6));
        }
        return "admin/analytics";
    }

    @GetMapping("/{student}/attempts")
    String attempts(@PathVariable long student, @RequestParam(defaultValue = "0") int page, Model m) {
        var result = analytics.students(0, 1, student, null, Activity.ALL);
        if (result.items().isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        m.addAttribute("student", result.items().getFirst()).addAttribute("history", trainer.history(student, null, page, 12));
        return "student/history";
    }
}
