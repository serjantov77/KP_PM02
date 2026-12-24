package com.educationplatform.controller.api;


import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.web.util.UriUtils;
import com.educationplatform.exception.ApiError;
import com.educationplatform.exception.ApiException;
import com.educationplatform.repository.StudentAnalyticsRepository.Activity;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.HttpStatus;
import com.educationplatform.dto.AnalyticsDtos.CourseResults;
import com.educationplatform.dto.AnalyticsDtos.StudentResults;
import com.educationplatform.service.StudentAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/analytics/students")
@Tag(name = "Аналитика студентов · ADMIN")
@SecurityRequirement(name = "basicAuth")
@ApiResponse(responseCode = "400", description = "Некорректная страница или идентификатор",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "401", description = "Требуется вход",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "403", description = "Требуется роль ADMIN",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "500", description = "Несогласованные данные прогресса",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
public class AdminAnalyticsController {
    private final StudentAnalyticsService analytics;

    public AdminAnalyticsController(StudentAnalyticsService analytics) {
        this.analytics = analytics;
    }

    @GetMapping
    @Operation(summary = "Студенты по убыванию ID и общие итоги",
            description = "Фильтры меняют items и totalElements, но не summary. Укажите studentId или X-Student-Search (точный логин либо часть ФИО без учёта регистра)."
                    + " Учитываются только опубликованные курсы. Завершения считаются по парам студент–курс.")
    @ApiResponse(responseCode = "200", description = "Сводка и страница студентов", useReturnTypeSchema = true)
    public StudentResults students(@RequestParam(defaultValue = "0") @Min(0) int page,
                                   @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
                                   @RequestParam(required = false) @Positive Long studentId,
                                   @RequestParam(defaultValue = "ALL") Activity activity,
                                   @Parameter(description = "Логин или часть ФИО в кодировке encodeURIComponent (UTF-8), до 150 символов")
                                   @RequestHeader(name = "X-Student-Search", required = false) String search) {
        if (studentId != null && search != null) {
            throw invalidSearch();
        }
        return analytics.students(page, size, studentId, search == null ? null : normalize(search), activity);
    }

    private String normalize(String search) {
        String value;
        try {
            value = UriUtils.decode(search, StandardCharsets.UTF_8)
                    .replaceAll("(?U)\\s+", " ").strip().toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException ex) {
            throw invalidSearch();
        }
        if (!value.matches("[a-z][a-z0-9._-]{2,39}|[а-яёa-z '’-]{1,150}")) {
            throw invalidSearch();
        }
        return value;
    }

    private ApiException invalidSearch() {
        return new ApiException(new ApiError(HttpStatus.BAD_REQUEST, "INVALID_SEARCH",
                "Укажите положительный ID или логин или часть ФИО."));
    }

    @GetMapping("/{studentId}/courses")
    @Operation(summary = "Результаты студента по всем опубликованным курсам в порядке ID",
            description = "Каждая решённая задача засчитывается один раз. Проценты округляются вниз.")
    @ApiResponse(responseCode = "200", description = "Страница курсов", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Студент не найден",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public CourseResults courses(@PathVariable @Positive long studentId,
                                 @RequestParam(defaultValue = "0") @Min(0) int page,
                                 @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return analytics.courses(studentId, page, size);
    }
}
