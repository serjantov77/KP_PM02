package com.educationplatform.service;

import com.educationplatform.dto.Credentials;

import java.util.Map;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.stereotype.Component;

@Component
@Profile("demo")
class DemoAdminInitializer implements ApplicationRunner {

    private final ConfigurableEnvironment environment;
    private final AccountService accounts;

    DemoAdminInitializer(ConfigurableEnvironment environment, AccountService accounts) {
        this.environment = environment;
        this.accounts = accounts;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        Map<String, Object> variables = environment.getSystemEnvironment();
        String login = (String) variables.get("DEMO_ADMIN_LOGIN");
        String password = (String) variables.get("DEMO_ADMIN_PASSWORD");
        if (login == null && password == null) {
            return;
        }
        if (login == null || password == null) {
            throw new IllegalStateException("Для демонстрационного администратора задайте обе переменные: "
                    + "DEMO_ADMIN_LOGIN и DEMO_ADMIN_PASSWORD.");
        }
        accounts.ensureDemoAdmin(new Credentials(login, "Администратор платформы", password));
    }
}
