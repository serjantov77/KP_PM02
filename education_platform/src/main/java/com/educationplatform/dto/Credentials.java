package com.educationplatform.dto;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record Credentials(
        @Schema(description = "От 3 до 40 символов, первая буква латинская. Регистр не учитывается.", example = "student01", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Pattern(regexp = "[a-z][a-z0-9._-]{2,39}") String login,
        @Schema(description = "ФИО, от 2 до 150 символов.", example = "Иванов Иван Петрович", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Size(min = 2, max = 150)
        @Pattern(regexp = "[А-Яа-яЁёA-Za-z]+(?:[ '’-][А-Яа-яЁёA-Za-z]+)*") String fullName,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @Schema(accessMode = Schema.AccessMode.WRITE_ONLY, requiredMode = Schema.RequiredMode.REQUIRED, format = "password",
                description = "Минимум 8 символов и максимум 72 байта UTF-8.")
        String password) {

    public Credentials {
        login = normalizeLogin(login);
        fullName = fullName == null ? null : fullName.replaceAll("(?U)\\s+", " ").strip();
    }

    @JsonCreator
    static Credentials fromJson(@JsonProperty("login") JsonNode login,
                                @JsonProperty("fullName") JsonNode fullName,
                                @JsonProperty("password") JsonNode password) {
        return new Credentials(readText(login), readText(fullName), readText(password));
    }

    private static String readText(JsonNode value) {
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isTextual()) {
            throw new IllegalArgumentException("Expected a text field.");
        }
        return value.textValue();
    }

    public static String normalizeLogin(String login) {
        if (login == null) return null;
        String stripped = login.strip();
        return stripped.chars().allMatch(c -> c < 128) ? stripped.toLowerCase(Locale.ROOT) : stripped;
    }

    public static boolean isPasswordValid(String password) {
        return password != null && password.codePointCount(0, password.length()) >= 8
                && password.length() <= 72 && StandardCharsets.UTF_8.newEncoder().canEncode(password)
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    @Override
    public String toString() {
        return "Credentials[redacted]";
    }
}
