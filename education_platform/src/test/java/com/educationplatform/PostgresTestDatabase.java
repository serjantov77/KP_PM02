package com.educationplatform;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.PostgreSQLContainer;

/** One disposable schema per test class. Never read the application's DB_URL. */
public final class PostgresTestDatabase {
    private static final String LOCAL_NAME = "education_platform_test";
    private static final String LOCAL_URL = "jdbc:postgresql://localhost:5432/" + LOCAL_NAME;

    private final String database;
    private final String schema = "kp_it_" + UUID.randomUUID().toString().replace("-", "");
    private final PostgreSQLContainer<?> container;
    private final String url;
    private final String user;
    private final String password;

    public PostgresTestDatabase(String property, String containerName) {
        switch (System.getProperty(property, "")) {
            case "local" -> {
                database = LOCAL_NAME;
                url = LOCAL_URL;
                user = "education_app";
                password = System.getenv("DB_PASSWORD");
                if (password == null || password.isBlank()) {
                    throw new IllegalStateException("Local PostgreSQL IT requires DB_PASSWORD");
                }
                container = null;
            }
            case "true" -> {
                database = containerName;
                container = new PostgreSQLContainer<>("postgres:19").withDatabaseName(database);
                container.start();
                url = container.getJdbcUrl();
                user = container.getUsername();
                password = container.getPassword();
            }
            default -> throw new IllegalStateException("Explicit PostgreSQL test mode required");
        }
        // Class initialization precedes Spring's context refresh and all migrations.
        schemaCommand("CREATE SCHEMA " + schema);
    }

    private void schemaCommand(String ddl) {
        try (var connection = DriverManager.getConnection(url, user, password);
             var statement = connection.createStatement()) {
            try (var result = statement.executeQuery("SELECT current_database()")) {
                if (!result.next() || !database.equals(result.getString(1))) {
                    throw new IllegalStateException("Refusing to use a different database");
                }
            }
            statement.execute(ddl);
        } catch (SQLException ex) {
            throw new IllegalStateException("PostgreSQL test schema unavailable, SQLSTATE " + ex.getSQLState(), ex);
        }
    }

    public String name() {
        return database;
    }

    public void configure(DynamicPropertyRegistry registry) {
        String scoped = url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema;
        registry.add("spring.datasource.url", () -> scoped);
        registry.add("spring.datasource.hikari.jdbc-url", () -> scoped);
        registry.add("spring.datasource.username", () -> user);
        registry.add("spring.datasource.password", () -> password);
        registry.add("spring.datasource.hikari.schema", () -> schema);
        registry.add("spring.flyway.url", () -> scoped);
        registry.add("spring.flyway.user", () -> user);
        registry.add("spring.flyway.password", () -> password);
        registry.add("spring.flyway.default-schema", () -> schema);
        registry.add("spring.flyway.schemas", () -> schema);
        // Resolve unqualified ORM queries via currentSchema, just like the production mapping.
        registry.add("spring.sql.init.mode", () -> "never");
    }

    public void close() {
        if (container != null) {
            container.stop();
        } else {
            // Only our successfully created random schema, after a fresh database check.
            schemaCommand("DROP SCHEMA " + schema + " CASCADE");
        }
    }
}
