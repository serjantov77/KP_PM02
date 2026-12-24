package com.educationplatform.controller.api;


import java.util.List;

import com.educationplatform.dto.ContentDtos.AdminCourse;
import com.educationplatform.dto.ContentDtos.AdminLesson;
import com.educationplatform.dto.ContentDtos.AdminTask;
import com.educationplatform.dto.ContentDtos.CourseRequest;
import com.educationplatform.dto.ContentDtos.LessonRequest;
import com.educationplatform.dto.ContentDtos.PageResponse;
import com.educationplatform.dto.ContentDtos.TaskRequest;
import com.educationplatform.service.ContentService;
import com.educationplatform.exception.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/v1/admin", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Учебный контент · ADMIN")
@SecurityRequirement(name = "basicAuth")
@ApiResponse(responseCode = "400", description = "Некорректный запрос",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "401", description = "Требуется аутентификация",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "403", description = "Требуется роль ADMIN или действительный CSRF-токен для записи",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
public class AdminContentController {

    private static final String CSRF = "Токен из GET /api/v1/auth/csrf. Отправьте с cookie XSRF-TOKEN.";

    private final ContentService content;

    public AdminContentController(ContentService content) {
        this.content = content;
    }

    @GetMapping("/courses")
    @Operation(summary = "Список курсов администратора", description = "Доступ: ADMIN.")
    @ApiResponse(responseCode = "200", description = "Успешно")
    public PageResponse<AdminCourse> listCourses(@RequestParam(defaultValue = "0") @Min(0) int page,
                                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return content.adminCourses(page, size);
    }

    @PostMapping("/courses")
    @Operation(summary = "Создать черновик курса", description = "Доступ: ADMIN.")
    @Parameter(name = "X-XSRF-TOKEN", in = ParameterIn.HEADER, required = true, description = CSRF)
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "Ресурс создан")
    @ApiResponse(responseCode = "413", description = "Тело JSON превышает 256 КиБ",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AdminCourse createCourse(@Valid @RequestBody CourseRequest request) {
        return content.createCourse(request);
    }

    @GetMapping("/courses/{id}")
    @Operation(summary = "Получить курс администратора", description = "Доступ: ADMIN.")
    @ApiResponse(responseCode = "200", description = "Успешно")
    @ApiResponse(responseCode = "404", description = "Материал не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AdminCourse getCourse(@PathVariable @Positive long id) {
        return content.adminCourse(id);
    }

    @PutMapping("/courses/{id}")
    @Operation(summary = "Обновить черновик курса", description = "Доступ: ADMIN.")
    @Parameter(name = "X-XSRF-TOKEN", in = ParameterIn.HEADER, required = true, description = CSRF)
    @ApiResponse(responseCode = "200", description = "Успешно")
    @ApiResponse(responseCode = "404", description = "Материал не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Курс опубликован",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "413", description = "Тело JSON превышает 256 КиБ",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AdminCourse updateCourse(@PathVariable @Positive long id, @Valid @RequestBody CourseRequest request) {
        return content.updateCourse(id, request);
    }

    @GetMapping("/courses/{courseId}/lessons")
    @Operation(summary = "Получить уроки курса в порядке позиций", description = "Доступ: ADMIN.")
    @ApiResponse(responseCode = "200", description = "Успешно")
    @ApiResponse(responseCode = "404", description = "Материал не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public List<AdminLesson> listLessons(@PathVariable @Positive long courseId) {
        return content.adminLessons(courseId);
    }

    @PostMapping("/courses/{courseId}/lessons")
    @Operation(summary = "Добавить урок в черновик", description = "Доступ: ADMIN.")
    @Parameter(name = "X-XSRF-TOKEN", in = ParameterIn.HEADER, required = true, description = CSRF)
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "Ресурс создан")
    @ApiResponse(responseCode = "404", description = "Материал не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Курс опубликован или позиция уже занята",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "413", description = "Тело JSON превышает 256 КиБ",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AdminLesson createLesson(@PathVariable @Positive long courseId, @Valid @RequestBody LessonRequest request) {
        return content.createLesson(courseId, request);
    }

    @GetMapping("/lessons/{id}")
    @Operation(summary = "Получить урок администратора", description = "Доступ: ADMIN.")
    @ApiResponse(responseCode = "200", description = "Успешно")
    @ApiResponse(responseCode = "404", description = "Материал не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AdminLesson getLesson(@PathVariable @Positive long id) {
        return content.adminLesson(id);
    }

    @PutMapping("/lessons/{id}")
    @Operation(summary = "Обновить урок черновика", description = "Доступ: ADMIN.")
    @Parameter(name = "X-XSRF-TOKEN", in = ParameterIn.HEADER, required = true, description = CSRF)
    @ApiResponse(responseCode = "200", description = "Успешно")
    @ApiResponse(responseCode = "404", description = "Материал не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Курс опубликован или позиция уже занята",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "413", description = "Тело JSON превышает 256 КиБ",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AdminLesson updateLesson(@PathVariable @Positive long id, @Valid @RequestBody LessonRequest request) {
        return content.updateLesson(id, request);
    }

    @GetMapping("/lessons/{lessonId}/tasks")
    @Operation(summary = "Получить задачи урока в порядке позиций", description = "Доступ: ADMIN.")
    @ApiResponse(responseCode = "200", description = "Успешно")
    @ApiResponse(responseCode = "404", description = "Материал не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public List<AdminTask> listTasks(@PathVariable @Positive long lessonId) {
        return content.adminTasks(lessonId);
    }

    @PostMapping("/lessons/{lessonId}/tasks")
    @Operation(summary = "Добавить задачу в черновик", description = "Доступ: ADMIN.")
    @Parameter(name = "X-XSRF-TOKEN", in = ParameterIn.HEADER, required = true, description = CSRF)
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "Ресурс создан")
    @ApiResponse(responseCode = "404", description = "Материал не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Курс опубликован или позиция уже занята",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "413", description = "Тело JSON превышает 256 КиБ",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AdminTask createTask(@PathVariable @Positive long lessonId, @Valid @RequestBody TaskRequest request) {
        return content.createTask(lessonId, request);
    }

    @GetMapping("/tasks/{id}")
    @Operation(summary = "Получить задачу с эталоном", description = "Доступ: ADMIN.")
    @ApiResponse(responseCode = "200", description = "Успешно")
    @ApiResponse(responseCode = "404", description = "Материал не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AdminTask getTask(@PathVariable @Positive long id) {
        return content.adminTask(id);
    }

    @PutMapping("/tasks/{id}")
    @Operation(summary = "Обновить задачу черновика", description = "Доступ: ADMIN.")
    @Parameter(name = "X-XSRF-TOKEN", in = ParameterIn.HEADER, required = true, description = CSRF)
    @ApiResponse(responseCode = "200", description = "Успешно")
    @ApiResponse(responseCode = "404", description = "Материал не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Курс опубликован или позиция уже занята",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "413", description = "Тело JSON превышает 256 КиБ",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AdminTask updateTask(@PathVariable @Positive long id, @Valid @RequestBody TaskRequest request) {
        return content.updateTask(id, request);
    }

    @PostMapping("/courses/{id}/publish")
    @Operation(summary = "Опубликовать курс или вернуть уже опубликованный", description = "Доступ: ADMIN.")
    @Parameter(name = "X-XSRF-TOKEN", in = ParameterIn.HEADER, required = true, description = CSRF)
    @ApiResponse(responseCode = "200", description = "Успешно")
    @ApiResponse(responseCode = "404", description = "Материал не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Курс неполный",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public AdminCourse publishCourse(@PathVariable @Positive long id) {
        return content.publishCourse(id);
    }
}
