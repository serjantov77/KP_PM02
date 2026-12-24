# КодПрактика · Spring MVC

Один серверный JAR. Для запуска нужны JDK 21, Maven 3.9 и PostgreSQL. В IntelliJ откройте pom.xml и запустите EducationPlatformApplication. В командной строке из корня проекта при доступных java и mvn:

```powershell
mvn spring-boot:run
```

Или после сборки:

```powershell
java -jar target/education-platform-thymeleaf-0.1.0-SNAPSHOT.jar
```

- [Вход](http://127.0.0.1:8080/login), [Swagger UI](http://127.0.0.1:8080/swagger-ui.html).
- Локальная демонстрация — база education_platform_test на localhost:5432, схема kp_thymeleaf, роль education_app, пароль из DB_PASSWORD. Глобальный DB_URL не используется. Не задавайте сторонние SPRING_DATASOURCE_* и SPRING_FLYWAY_*. В этой схеме уже подготовлено 990 строк. Повторно наполнять её не нужно.
- Только для закрытого стенда — admin / admin123, student01 … student29 / student123. Не используйте эти пароли для реальных аккаунтов.
- Для нового пустого стенда создайте указанную тестовую базу и предоставьте роли право создавать схемы. Первый запуск создаёт схему и применяет V1. В DBeaver выберите именно education_platform_test и активную схему kp_thymeleaf, проверьте SELECT current_database(), current_schema(). Только для пустых таблиц выполните benchmarks/demo_seed.sql целиком, затем demo_verify.sql. Скрипты принимают только тестовую БД. Для отдельного администратора вместо демонабора предусмотрен профиль demo с DEMO_ADMIN_LOGIN и DEMO_ADMIN_PASSWORD.
- Для другой существующей схемы той же структуры требуется указать её через KP_SCHEMA в параметрах процесса. Не подключайте к рабочей базе тесты и демонабор. Не меняйте V1.
- Для всех тестов без Docker остановите запущенный JAR и выполните:

```powershell
mvn clean verify "-Dcontent.postgres.it=local" "-Dtrainer.postgres.it=local"
```

Без параметров интеграционные классы пропускаются. Для первого разрешения зависимостей требуется доступ к Maven Central. Для повторной сборки с полным кэшем можно добавить -o. См. [протокол](documentation/REPORT.md).
