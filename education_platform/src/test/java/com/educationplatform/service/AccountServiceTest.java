package com.educationplatform.service;

import com.educationplatform.dto.Credentials;
import com.educationplatform.entity.User;
import com.educationplatform.entity.UserRole;
import com.educationplatform.repository.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.educationplatform.exception.ApiException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    private static final String LOGIN = "learner";
    private static final String PASSWORD = "test-password";
    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

    @Mock
    private UserRepository users;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private AccountService accounts;

    @BeforeEach
    void setUp() {
        accounts = new AccountService(users, encoder, VALIDATORS.getValidator());
    }

    @AfterAll
    static void closeValidatorFactory() {
        VALIDATORS.close();
    }

    @Test
    void registersNormalizedStudentUsingABcryptHash() {
        User stored = new User(LOGIN, "Иван Иванов", "stored-hash", UserRole.STUDENT);
        when(users.insertIfLoginAvailable(eq(LOGIN), eq("Иван Иванов"), anyString(), eq("STUDENT"))).thenReturn(1);
        when(users.findByLogin(LOGIN)).thenReturn(Optional.of(stored));

        assertThat(accounts.register(new Credentials("  Learner  ", "Иван Иванов", PASSWORD))).isSameAs(stored);

        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(users).insertIfLoginAvailable(eq(LOGIN), eq("Иван Иванов"), hash.capture(), eq("STUDENT"));
        assertThat(hash.getValue()).startsWith("$2").isNotEqualTo(PASSWORD);
        assertThat(encoder.matches(PASSWORD, hash.getValue())).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"short", "🔑🔑🔑🔑🔑🔑🔑", "🔑🔑🔑🔑🔑🔑🔑🔑🔑🔑🔑🔑🔑🔑🔑🔑🔑🔑🔑"})
    void rejectsPasswordsOutsideCharacterOrByteLimits(String password) {
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> accounts.register(new Credentials(LOGIN, "Иван Иванов", password)))
                .satisfies(error -> assertThat(error.error().fieldErrors()).containsOnlyKeys("password"));
        verifyNoInteractions(users);
    }

    @Test
    void supportsBoundaryOfExactly72Utf8Bytes() {
        assertThat(Credentials.isPasswordValid("🔑".repeat(18))).isTrue();
    }

    @Test
    void rejectsInvalidLoginBeforeAttemptingInsert() {
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> accounts.register(new Credentials("invalid address", "Иван Иванов", PASSWORD)))
                .satisfies(error -> assertThat(error.error().fieldErrors()).containsOnlyKeys("login"));
        verifyNoInteractions(users);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "А", "Иван1", "Иван--Иванов", "Иван\\u0000"})
    void rejectsInvalidNamesBeforeInsert(String name) {
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> accounts.register(new Credentials(LOGIN, name, PASSWORD)))
                .satisfies(e -> assertThat(e.error().fieldErrors()).containsOnlyKeys("fullName"));
        verifyNoInteractions(users);
    }

    @Test
    void normalizesNameAndValidatesLoginBoundaries() {
        var c = new Credentials(" A_b-1.X ", "  Ёлкин   Пётр-Илья ", PASSWORD);
        assertThat(c.fullName()).isEqualTo("Ёлкин Пётр-Илья");
        assertThat(c.login()).isEqualTo("a_b-1.x");
        var validator = VALIDATORS.getValidator();
        for (String login : java.util.List.of("абв", "123", "aa", "a".repeat(41), "a@b", "Kab")) {
            assertThat(validator.validate(new Credentials(login, c.fullName(), PASSWORD))).isNotEmpty();
        }
        for (String login : java.util.List.of("abc", "A".repeat(40))) {
            assertThat(validator.validate(new Credentials(login, "Я".repeat(150), PASSWORD))).isEmpty();
        }
        assertThat(validator.validate(new Credentials(LOGIN, "Я".repeat(151), PASSWORD))).isNotEmpty();
    }

    @Test
    void reportsConflictWhenDatabaseDeclinesInsert() {
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> accounts.register(new Credentials(LOGIN, "Иван Иванов", PASSWORD)))
                .satisfies(error -> {
                    assertThat(error.error().status()).isEqualTo(409);
                    assertThat(error.error().code()).isEqualTo("LOGIN_ALREADY_EXISTS");
                });
        verify(users).insertIfLoginAvailable(eq(LOGIN), eq("Иван Иванов"), anyString(), eq("STUDENT"));
        verifyNoMoreInteractions(users);
    }

    @Test
    void insertsDemoAdminUsingABcryptHash() {
        when(users.insertIfLoginAvailable(eq(LOGIN), eq("Иван Иванов"), anyString(), eq("ADMIN"))).thenReturn(1);

        accounts.ensureDemoAdmin(new Credentials(" Learner ", "Иван Иванов", PASSWORD));

        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(users).insertIfLoginAvailable(eq(LOGIN), eq("Иван Иванов"), hash.capture(), eq("ADMIN"));
        assertThat(encoder.matches(PASSWORD, hash.getValue())).isTrue();
    }

    @Test
    void rejectsInvalidDemoCredentialsWithoutLeakingValues() {
        assertThatIllegalStateException().isThrownBy(() -> accounts.ensureDemoAdmin(new Credentials("bad-address", "Иван Иванов", "short")))
                .withMessageContaining("некорректны")
                .withMessageNotContaining("bad-address")
                .withMessageNotContaining("short");
        verifyNoInteractions(users);
    }

    @Test
    void leavesExistingAdminUnchanged() {
        when(users.findByLogin(LOGIN)).thenReturn(Optional.of(new User(LOGIN, "Иван Иванов", "existing-hash", UserRole.ADMIN)));

        accounts.ensureDemoAdmin(new Credentials(LOGIN, "Иван Иванов", PASSWORD));

        verify(users).findByLogin(LOGIN);
        verifyNoMoreInteractions(users);
    }

    @Test
    void refusesToPromoteExistingStudent() {
        when(users.findByLogin(LOGIN)).thenReturn(Optional.of(new User(LOGIN, "Иван Иванов", "existing-hash", UserRole.STUDENT)));

        assertThatIllegalStateException().isThrownBy(() -> accounts.ensureDemoAdmin(new Credentials(LOGIN, "Иван Иванов", PASSWORD)))
                .withMessageContaining("занят студентом").withMessageNotContaining(LOGIN);
        verify(users).findByLogin(LOGIN);
        verifyNoMoreInteractions(users);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void inspectsWinningRoleAfterConcurrentInsert(boolean adminWon) {
        UserRole winningRole = adminWon ? UserRole.ADMIN : UserRole.STUDENT;
        when(users.findByLogin(LOGIN)).thenReturn(Optional.empty())
                .thenReturn(Optional.of(new User(LOGIN, "Иван Иванов", "winning-hash", winningRole)));

        if (adminWon) {
            accounts.ensureDemoAdmin(new Credentials(LOGIN, "Иван Иванов", PASSWORD));
        } else {
            assertThatIllegalStateException().isThrownBy(() -> accounts.ensureDemoAdmin(new Credentials(LOGIN, "Иван Иванов", PASSWORD)))
                    .withMessageContaining("занят студентом");
        }
        verify(users).insertIfLoginAvailable(eq(LOGIN), eq("Иван Иванов"), anyString(), eq("ADMIN"));
    }
}
