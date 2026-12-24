package com.educationplatform.service;

import com.educationplatform.dto.Credentials;
import com.educationplatform.entity.User;
import com.educationplatform.entity.UserRole;
import com.educationplatform.repository.UserRepository;
import com.educationplatform.security.AuthenticatedUser;

import java.util.LinkedHashMap;
import java.util.Map;

import com.educationplatform.exception.ApiError;
import com.educationplatform.exception.ApiException;
import jakarta.validation.Validator;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService implements UserDetailsService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Validator validator;

    AccountService(UserRepository users, PasswordEncoder passwordEncoder, Validator validator) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.validator = validator;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public User register(Credentials credentials) {
        Map<String, String> errors = validate(credentials);
        if (!errors.isEmpty()) {
            throw new ApiException(new ApiError(HttpStatus.BAD_REQUEST.value(), "VALIDATION_FAILED",
                    "Проверьте данные регистрации.", errors));
        }

        if (insert(credentials, UserRole.STUDENT) == 0) {
            throw new ApiException(new ApiError(HttpStatus.CONFLICT, "LOGIN_ALREADY_EXISTS",
                    "Пользователь с таким логином уже существует."));
        }
        return findInsertedAccount(credentials.login());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void ensureDemoAdmin(Credentials credentials) {
        Map<String, String> errors = validate(credentials);
        if (!errors.isEmpty()) {
            throw new IllegalStateException("Данные демонстрационного администратора некорректны. "
                    + "Проверьте логин, ФИО и длину пароля.");
        }

        User account = users.findByLogin(credentials.login()).orElse(null);
        if (account == null) {
            if (insert(credentials, UserRole.ADMIN) == 1) {
                return;
            }
            // After a concurrent insert, read the winning row in a fresh READ COMMITTED statement.
            account = findInsertedAccount(credentials.login());
        }
        if (account.getRole() != UserRole.ADMIN) {
            throw new IllegalStateException("Логин демонстрационного администратора занят студентом.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String login) {
        return users.findByLogin(Credentials.normalizeLogin(login))
                .map(AuthenticatedUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("Пользователь не найден."));
    }

    private Map<String, String> validate(Credentials credentials) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (!validator.validateProperty(credentials, "login").isEmpty()) {
            errors.put("login", "Введите от 3 до 40 символов. Начните с латинской буквы, далее допустимы латинские буквы, цифры, точка, дефис и подчёркивание.");
        }
        if (!validator.validateProperty(credentials, "fullName").isEmpty()) {
            errors.put("fullName", "Введите ФИО длиной от 2 до 150 символов. Допустимы русские и латинские буквы, пробелы, дефисы и апострофы.");
        }
        if (!Credentials.isPasswordValid(credentials.password())) {
            errors.put("password", "Пароль должен содержать минимум 8 символов и максимум 72 байта UTF-8.");
        }
        return errors;
    }

    private int insert(Credentials credentials, UserRole role) {
        return users.insertIfLoginAvailable(credentials.login(), credentials.fullName(),
                passwordEncoder.encode(credentials.password()), role.name());
    }

    private User findInsertedAccount(String login) {
        return users.findByLogin(login).orElseThrow(() -> new IllegalStateException(
                "Не удалось прочитать сохранённую учётную запись."));
    }
}
