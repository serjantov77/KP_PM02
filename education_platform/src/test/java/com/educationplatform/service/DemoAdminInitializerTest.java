package com.educationplatform.service;

import com.educationplatform.dto.Credentials;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.core.env.ConfigurableEnvironment;

class DemoAdminInitializerTest {

    private final Map<String, Object> variables = new HashMap<>();
    private final ConfigurableEnvironment environment = mock(ConfigurableEnvironment.class);
    private final AccountService accounts = mock(AccountService.class);
    private final DemoAdminInitializer initializer = new DemoAdminInitializer(environment, accounts);

    @BeforeEach
    void useRawEnvironmentVariables() {
        when(environment.getSystemEnvironment()).thenReturn(variables);
    }

    @Test
    void skipsWhenBothVariablesAreAbsent() {
        initializer.run(new DefaultApplicationArguments());
        verifyNoInteractions(accounts);
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEMO_ADMIN_LOGIN", "DEMO_ADMIN_PASSWORD"})
    void failsWithoutLeakingTheOnlyConfiguredValue(String variable) {
        variables.put(variable, "synthetic-value");
        assertThatIllegalStateException().isThrownBy(() -> initializer.run(new DefaultApplicationArguments()))
                .withMessageContaining("DEMO_ADMIN_LOGIN и DEMO_ADMIN_PASSWORD")
                .withMessageNotContaining("synthetic-value");
        verifyNoInteractions(accounts);
    }

    @Test
    void delegatesWhenBothVariablesArePresent() {
        variables.put("DEMO_ADMIN_LOGIN", " ADMIN ");
        variables.put("DEMO_ADMIN_PASSWORD", "test-${password}");
        initializer.run(new DefaultApplicationArguments());
        verify(accounts).ensureDemoAdmin(new Credentials("admin", "Администратор платформы", "test-${password}"));
    }
}
