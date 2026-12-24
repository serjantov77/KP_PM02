package com.educationplatform.controller.api;

import com.educationplatform.dto.Credentials;
import com.educationplatform.entity.User;
import com.educationplatform.entity.UserRole;
import com.educationplatform.security.AuthenticatedUser;
import com.educationplatform.service.AccountService;

import com.educationplatform.exception.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Учётные записи")
@SecurityScheme(name = "basicAuth", type = SecuritySchemeType.HTTP, scheme = "basic",
        description = "Логин и пароль учётной записи.")
public class AuthController {

    private final AccountService accounts;

    AuthController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/csrf")
    @Operation(summary = "Получить CSRF-токен", description = "Браузер сохраняет cookie XSRF-TOKEN. "
            + "Для изменяющего запроса передайте token из JSON в заголовке с именем headerName.")
    @ApiResponse(responseCode = "200", description = "CSRF-токен и имя заголовка")
    public ResponseEntity<CsrfResponse> csrf(@Parameter(hidden = true) @RequestAttribute("_csrf") CsrfToken token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new CsrfResponse(token.getToken(), token.getHeaderName()));
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Зарегистрировать студента", parameters = @Parameter(
            name = "X-XSRF-TOKEN", in = ParameterIn.HEADER, required = true,
            description = "Поле token из GET /api/v1/auth/csrf. Отправьте с cookie XSRF-TOKEN."))
    @ApiResponse(responseCode = "201", description = "Создана учётная запись STUDENT")
    @ApiResponse(responseCode = "400", description = "Некорректные данные",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "403", description = "Отсутствует или недействителен CSRF-токен",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Логин уже занят",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "413", description = "Тело JSON превышает 256 КиБ",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public UserResponse register(@RequestBody Credentials credentials) {
        User user = accounts.register(credentials);
        return new UserResponse(user.getId(), user.getLogin(), user.getFullName(), user.getRole());
    }

    @GetMapping("/me")
    @Operation(summary = "Получить текущего пользователя", security = @SecurityRequirement(name = "basicAuth"))
    @ApiResponse(responseCode = "200", description = "Текущий пользователь")
    @ApiResponse(responseCode = "401", description = "Требуются действительные учётные данные",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public UserResponse me(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        return new UserResponse(user.id(), user.getUsername(), user.fullName(), user.role());
    }

    public record CsrfResponse(String token, String headerName) {
    }

    public record UserResponse(Long id, String login, String fullName, UserRole role) {
    }
}
