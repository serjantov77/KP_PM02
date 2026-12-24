package com.educationplatform.controller.api;


import com.educationplatform.dto.ContentDtos.PageResponse;
import com.educationplatform.dto.ContentDtos.StudentCourse;
import com.educationplatform.dto.ContentDtos.StudentCourseDetails;
import com.educationplatform.dto.ContentDtos.StudentLesson;
import com.educationplatform.service.ContentService;
import com.educationplatform.exception.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Учебный каталог · STUDENT")
@SecurityRequirement(name = "basicAuth")
@ApiResponse(responseCode = "400", description = "Некорректные параметры",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "401", description = "Требуется аутентификация",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "403", description = "Требуется роль STUDENT",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
public class StudentContentController {

    private final ContentService content;

    public StudentContentController(ContentService content) {
        this.content = content;
    }

    @GetMapping("/courses")
    @Operation(summary = "Получить каталог опубликованных курсов", description = "Доступ: STUDENT.")
    @ApiResponse(responseCode = "200", description = "Опубликованные курсы по возрастанию ID")
    public PageResponse<StudentCourse> listCourses(@RequestParam(defaultValue = "0") @Min(0) int page,
                                                   @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return content.studentCourses(page, size);
    }

    @GetMapping("/courses/{courseId}")
    @Operation(summary = "Получить опубликованный курс с уроками", description = "Доступ: STUDENT.")
    @ApiResponse(responseCode = "200", description = "Курс и упорядоченные уроки")
    @ApiResponse(responseCode = "404", description = "Курс отсутствует или скрыт",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public StudentCourseDetails getCourse(@PathVariable @Positive long courseId) {
        return content.studentCourse(courseId);
    }

    @GetMapping("/lessons/{lessonId}")
    @Operation(summary = "Получить теорию и задачи опубликованного урока", description = "Доступ: STUDENT.")
    @ApiResponse(responseCode = "200", description = "Урок и задачи без эталонов")
    @ApiResponse(responseCode = "404", description = "Урок отсутствует или скрыт",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public StudentLesson getLesson(@PathVariable @Positive long lessonId) {
        return content.studentLesson(lessonId);
    }
}
