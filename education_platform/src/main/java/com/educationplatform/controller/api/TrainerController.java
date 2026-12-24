package com.educationplatform.controller.api;


import com.educationplatform.security.AuthenticatedUser;
import com.educationplatform.exception.ApiError;
import com.educationplatform.dto.TrainerDtos.CourseProgress;
import com.educationplatform.dto.TrainerDtos.HistoryPage;
import com.educationplatform.dto.TrainerDtos.Submission;
import com.educationplatform.dto.TrainerDtos.SubmissionResult;
import com.educationplatform.service.TrainerService;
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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Тренажёр · STUDENT")
@SecurityRequirement(name = "basicAuth")
@ApiResponse(responseCode = "400", description = "Некорректный запрос",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "401", description = "Требуется аутентификация",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "403", description = "Требуется роль STUDENT или действительный CSRF-токен для записи",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "500", description = "Внутренняя ошибка без технических подробностей",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
public class TrainerController {
    private final TrainerService trainer;

    public TrainerController(TrainerService trainer) {
        this.trainer = trainer;
    }

    @PostMapping("/tasks/{taskId}/attempts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Отправить текстовое решение SQL или Java", description = """
            Доступ: STUDENT. SQL и Java проверяются как текст, без исполнения и компиляции.

            В решении и эталоне CRLF и одиночный CR заменяются на LF. Затем strip() удаляет
            пробельные символы только по краям всего текста. Внутренние пробелы и переносы строк,
            регистр, комментарии и пунктуация сохраняются и влияют на результат.

            ACCEPTED означает точное совпадение после нормализации. INCORRECT означает различие
            в тексте, даже если решения семантически эквивалентны. Соблюдайте ожидаемую форму
            ответа, указанную в условии задачи.
            """)
    @Parameter(name = "X-XSRF-TOKEN", in = ParameterIn.HEADER, required = true,
            description = "Токен из GET /api/v1/auth/csrf. Отправьте с cookie XSRF-TOKEN.")
    @ApiResponse(responseCode = "201", description = "Новая или ранее сохранённая попытка")
    @ApiResponse(responseCode = "404", description = "Задача отсутствует или скрыта",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Ключ использован с другой задачей или другим исходным текстом",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "413", description = "Тело JSON превышает 256 КиБ",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public SubmissionResult submit(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser student,
            @PathVariable @Positive long taskId,
            @Parameter(description = "UUID. Повтор с той же задачей и тем же исходным текстом возвращает сохранённую попытку.",
                    schema = @Schema(type = "string", format = "uuid"))
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody Submission submission) {
        return trainer.submit(student.id(), taskId, submission.submittedCode(), idempotencyKey);
    }

    @GetMapping("/me/attempts")
    @Operation(summary = "Получить свою историю попыток",
            description = "Доступ: STUDENT. Сначала новые попытки, при одинаковом времени — больший ID. "
                    + "Если page × size превышает 2147483647, запрос возвращает 400 INVALID_PAGE_OFFSET.")
    @ApiResponse(responseCode = "200", description = "Страница собственной истории")
    public HistoryPage history(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser student,
            @Parameter(description = "Ограничить историю одной задачей.")
            @RequestParam(required = false) @Positive Long taskId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return trainer.history(student.id(), taskId, page, size);
    }

    @GetMapping("/me/courses/{courseId}/progress")
    @Operation(summary = "Получить свой прогресс по опубликованному курсу", description = "Доступ: STUDENT.")
    @ApiResponse(responseCode = "200", description = "Процент прохождения и состояние уроков")
    @ApiResponse(responseCode = "404", description = "Курс отсутствует или скрыт",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public CourseProgress progress(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser student,
            @PathVariable @Positive long courseId) {
        return trainer.courseProgress(student.id(), courseId);
    }
}
