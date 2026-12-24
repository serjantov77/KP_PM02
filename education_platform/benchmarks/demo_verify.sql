-- SQL Editor DBeaver: выполнить весь скрипт после demo_seed.sql в education_platform_test.
-- Все проверки используют один снимок данных и не меняют данные или схему.
BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY;
-- Использовать активную схему с таблицами Flyway (для этой версии kp_thymeleaf).
SELECT set_config('search_path', format('pg_catalog, %I', current_schema()), true);
DO $guard$
BEGIN
    IF current_database() <> 'education_platform' THEN
        RAISE EXCEPTION 'Проверка рассчитана на education_platform, текущая база: %', current_database();
    END IF;
END;
$guard$;

-- 1–2. Объём всей базы и демонстрационного набора. Последующие действия в приложении
-- могут увеличить число уроков или заданий в учебных черновиках.
WITH fixture_users AS (
    SELECT id FROM users WHERE login ~ '^(admin|student(0[1-9]|[12][0-9]))$'
), fixture_courses AS (
    SELECT id FROM courses WHERE title IN ('Основы SQL', 'PostgreSQL на практике', 'Проектирование баз данных',
    'JOIN и агрегатные функции', 'Подзапросы и CTE', 'Индексы и оптимизация SQL',
    'Основы Java', 'Объектно-ориентированная Java', 'Коллекции Java', 'Практика SQL и Java')
), fixture_lessons AS (
    SELECT id FROM lessons WHERE course_id IN (SELECT id FROM fixture_courses)
), fixture_attempts AS (
    SELECT a.user_id, l.course_id
    FROM attempts a JOIN tasks t ON t.id = a.task_id JOIN lessons l ON l.id = t.lesson_id
    WHERE a.idempotency_key IN (SELECT md5('kodpraktika.test/education/attempt/' || n)::uuid::text FROM generate_series(1, 600) AS series(n))
), fixture_pairs AS (
    SELECT DISTINCT user_id, course_id FROM fixture_attempts
), counts AS (
    SELECT 'users' AS relation, (SELECT count(*) FROM users) AS all_rows,
           (SELECT count(*) FROM fixture_users) AS fixture_rows, 30 AS expected
    UNION ALL SELECT 'courses', (SELECT count(*) FROM courses), (SELECT count(*) FROM fixture_courses), 10
    UNION ALL SELECT 'lessons', (SELECT count(*) FROM lessons), (SELECT count(*) FROM fixture_lessons), 100
    UNION ALL SELECT 'tasks', (SELECT count(*) FROM tasks),
        (SELECT count(*) FROM tasks WHERE lesson_id IN (SELECT id FROM fixture_lessons)), 200
    UNION ALL SELECT 'attempts', (SELECT count(*) FROM attempts), (SELECT count(*) FROM fixture_attempts), 600
    UNION ALL SELECT 'progress', (SELECT count(*) FROM progress),
        (SELECT count(*) FROM progress p JOIN fixture_pairs f USING (user_id, course_id)), 50
)
SELECT coalesce(relation, 'TOTAL') AS relation, sum(all_rows) AS all_rows,
       sum(fixture_rows) AS fixture_rows, sum(expected) AS expected_initial,
       sum(fixture_rows) = sum(expected) AS matches_initial
FROM counts GROUP BY GROUPING SETS ((relation), ())
ORDER BY GROUPING(relation), relation;

-- Диагностика неполного или неоднозначного набора. Один UUID должен
-- принадлежать конкретному студенту, курсу, уроку и заданию.
WITH expected_courses(title) AS (VALUES
    ('Основы SQL'), ('PostgreSQL на практике'), ('Проектирование баз данных'),
    ('JOIN и агрегатные функции'), ('Подзапросы и CTE'), ('Индексы и оптимизация SQL'),
    ('Основы Java'), ('Объектно-ориентированная Java'), ('Коллекции Java'), ('Практика SQL и Java')
)
SELECT expected.title, count(c.id) AS courses_found
FROM expected_courses expected LEFT JOIN courses c ON c.title = expected.title
GROUP BY expected.title HAVING count(c.id) <> 1
ORDER BY expected.title;

WITH published_titles AS (
    SELECT ARRAY['Основы SQL', 'PostgreSQL на практике', 'Проектирование баз данных',
        'JOIN и агрегатные функции', 'Подзапросы и CTE', 'Индексы и оптимизация SQL',
        'Основы Java', 'Практика SQL и Java'] AS titles
), expected AS (
    SELECT md5('kodpraktika.test/education/attempt/' || n)::uuid::text AS key,
           1 + (n - 1) / 24 AS student,
           (n - 1) / 12 % 2 AS stage,
           (n - 1) % 12 / 4 AS lesson_step,
           1 + (n - 1) % 4 / 2 AS task_order
    FROM generate_series(1, 600) AS series(n)
), checked AS (
    SELECT e.key, count(a.id) AS rows_found,
           count(a.id) FILTER (
               WHERE u.login = format('student%s', lpad(e.student::text, 2, '0'))
                 AND u.role = 'STUDENT' AND c.status = 'PUBLISHED'
                 AND c.title = pt.titles[1 + (e.student - 1 + 3 * e.stage) % 8]
                 AND l.order_num = 1 + (e.student - 1) % 4 + e.lesson_step
                 AND t.order_num = e.task_order
           ) AS matched
    FROM expected e CROSS JOIN published_titles pt
    LEFT JOIN attempts a ON a.idempotency_key = e.key
    LEFT JOIN users u ON u.id = a.user_id
    LEFT JOIN tasks t ON t.id = a.task_id
    LEFT JOIN lessons l ON l.id = t.lesson_id
    LEFT JOIN courses c ON c.id = l.course_id
    GROUP BY e.key
)
SELECT count(*) FILTER (WHERE rows_found = 0) AS missing_attempt_keys,
       count(*) FILTER (WHERE rows_found > 1) AS duplicate_attempt_keys,
       count(*) FILTER (WHERE rows_found > 0 AND matched <> rows_found) AS incorrect_attempt_links
FROM checked;

-- 3–4. Роли и статусы демонстрационного набора.
SELECT role, count(*) AS users,
       count(*) FILTER (WHERE full_name IS NULL OR length(btrim(full_name)) < 2
          OR role <> CASE WHEN login = 'admin' THEN 'ADMIN' ELSE 'STUDENT' END
          OR password_hash !~ '^[$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}$') AS invalid_accounts
FROM users
WHERE login ~ '^(admin|student(0[1-9]|[12][0-9]))$'
GROUP BY role ORDER BY role;

SELECT status, count(*) AS courses FROM courses
WHERE title IN ('Основы SQL', 'PostgreSQL на практике', 'Проектирование баз данных',
    'JOIN и агрегатные функции', 'Подзапросы и CTE', 'Индексы и оптимизация SQL',
    'Основы Java', 'Объектно-ориентированная Java', 'Коллекции Java', 'Практика SQL и Java') GROUP BY status ORDER BY status;

-- 5. Количество уроков и задач по курсам. DISTINCT защищает подсчёт уроков
-- от размножения строк при JOIN tasks.
SELECT c.id, c.title, c.status, count(DISTINCT l.id) AS lessons, count(t.id) AS tasks,
       count(t.id) FILTER (WHERE t.language = 'SQL') AS sql_tasks,
       count(t.id) FILTER (WHERE t.language = 'JAVA') AS java_tasks
FROM courses c LEFT JOIN lessons l ON l.course_id = c.id LEFT JOIN tasks t ON t.lesson_id = l.id
WHERE c.title IN ('Основы SQL', 'PostgreSQL на практике', 'Проектирование баз данных',
    'JOIN и агрегатные функции', 'Подзапросы и CTE', 'Индексы и оптимизация SQL',
    'Основы Java', 'Объектно-ориентированная Java', 'Коллекции Java', 'Практика SQL и Java')
GROUP BY c.id, c.title, c.status ORDER BY c.title;

-- 6–7. Распределение языка и сложности, с промежуточными итогами по языку.
SELECT t.language, coalesce(t.difficulty, 'TOTAL') AS difficulty, count(*) AS tasks
FROM tasks t JOIN lessons l ON l.id = t.lesson_id JOIN courses c ON c.id = l.course_id
WHERE c.title IN ('Основы SQL', 'PostgreSQL на практике', 'Проектирование баз данных',
    'JOIN и агрегатные функции', 'Подзапросы и CTE', 'Индексы и оптимизация SQL',
    'Основы Java', 'Объектно-ориентированная Java', 'Коллекции Java', 'Практика SQL и Java')
GROUP BY GROUPING SETS ((t.language, t.difficulty), (t.language))
ORDER BY t.language, GROUPING(t.difficulty), difficulty;

-- 8–9. Сводка и история активности, включая демонстрационных студентов без попыток.
SELECT is_correct, count(*) AS attempts, min(submitted_at) AS first_at, max(submitted_at) AS last_at
FROM attempts WHERE idempotency_key IN (SELECT md5('kodpraktika.test/education/attempt/' || n)::uuid::text FROM generate_series(1, 600) AS series(n))
GROUP BY is_correct ORDER BY is_correct DESC;

SELECT u.login, count(a.id) AS attempts,
       count(a.id) FILTER (WHERE a.is_correct) AS accepted,
       count(a.id) FILTER (WHERE NOT a.is_correct) AS incorrect,
       count(DISTINCT a.task_id) AS distinct_tasks
FROM users u LEFT JOIN attempts a ON a.user_id = u.id AND a.idempotency_key IN (SELECT md5('kodpraktika.test/education/attempt/' || n)::uuid::text FROM generate_series(1, 600) AS series(n))
WHERE u.role = 'STUDENT' AND u.login ~ '^student(0[1-9]|[12][0-9])$'
GROUP BY u.id, u.login ORDER BY u.login;

-- Сверка вердиктов по точному правилу SolutionChecker, без вывода эталонов.
-- Ожидаются нули в обеих колонках.
WITH settings AS (
    SELECT U&'\0009\000A\000B\000C\000D\001C\001D\001E\001F\0020\1680\2000\2001\2002\2003\2004\2005\2006\2008\2009\200A\2028\2029\205F\3000' AS java_space
)
SELECT count(*) FILTER (WHERE a.is_correct IS DISTINCT FROM (
    btrim(replace(replace(a.submitted_code, E'\r\n', E'\n'), E'\r', E'\n'), s.java_space) COLLATE "C"
    = btrim(replace(replace(t.reference_answer, E'\r\n', E'\n'), E'\r', E'\n'), s.java_space)
)) AS verdict_mismatches,
       count(*) FILTER (WHERE u.role <> 'STUDENT' OR c.status <> 'PUBLISHED'
           OR u.login !~ '^student(0[1-9]|[12][0-9])$'
           OR c.title NOT IN ('Основы SQL', 'PostgreSQL на практике', 'Проектирование баз данных',
    'JOIN и агрегатные функции', 'Подзапросы и CTE', 'Индексы и оптимизация SQL',
    'Основы Java', 'Объектно-ориентированная Java', 'Коллекции Java', 'Практика SQL и Java')) AS invalid_fixture_attempts
FROM attempts a JOIN users u ON u.id = a.user_id
JOIN tasks t ON t.id = a.task_id JOIN lessons l ON l.id = t.lesson_id JOIN courses c ON c.id = l.course_id
CROSS JOIN settings s
WHERE a.idempotency_key IN (SELECT md5('kodpraktika.test/education/attempt/' || n)::uuid::text FROM generate_series(1, 600) AS series(n));

-- 10 и 12. Прогресс с учётом всех актуальных попыток демонстрационного пользователя
-- по этому курсу, включая попытки после наполнения. Пустой урок не завершён.
WITH fixture_attempt_pairs AS (
    SELECT DISTINCT a.user_id, l.course_id
    FROM attempts a JOIN users u ON u.id = a.user_id JOIN tasks t ON t.id = a.task_id
    JOIN lessons l ON l.id = t.lesson_id JOIN courses c ON c.id = l.course_id
    WHERE u.login ~ '^student(0[1-9]|[12][0-9])$'
      AND c.title IN ('Основы SQL', 'PostgreSQL на практике', 'Проектирование баз данных',
    'JOIN и агрегатные функции', 'Подзапросы и CTE', 'Индексы и оптимизация SQL',
    'Основы Java', 'Объектно-ориентированная Java', 'Коллекции Java', 'Практика SQL и Java')
), relevant_pairs AS (
    SELECT user_id, course_id FROM fixture_attempt_pairs
    UNION
    SELECT p.user_id, p.course_id
    FROM progress p JOIN users u ON u.id = p.user_id JOIN courses c ON c.id = p.course_id
    WHERE u.login ~ '^student(0[1-9]|[12][0-9])$'
      AND c.title IN ('Основы SQL', 'PostgreSQL на практике', 'Проектирование баз данных',
    'JOIN и агрегатные функции', 'Подзапросы и CTE', 'Индексы и оптимизация SQL',
    'Основы Java', 'Объектно-ориентированная Java', 'Коллекции Java', 'Практика SQL и Java')
), accepted_tasks AS (
    SELECT DISTINCT a.user_id, a.task_id FROM attempts a
    WHERE a.is_correct AND a.user_id IN (SELECT user_id FROM relevant_pairs)
), lesson_completion AS (
    SELECT rp.user_id, rp.course_id, l.id AS lesson_id,
           count(t.id) > 0 AND count(t.id) = count(a.task_id) AS completed
    FROM relevant_pairs rp LEFT JOIN lessons l ON l.course_id = rp.course_id
    LEFT JOIN tasks t ON t.lesson_id = l.id
    LEFT JOIN accepted_tasks a ON a.user_id = rp.user_id AND a.task_id = t.id
    GROUP BY rp.user_id, rp.course_id, l.id
), computed AS (
    SELECT user_id, course_id, count(lesson_id) AS total_lessons,
           count(*) FILTER (WHERE completed) AS completed_lessons
    FROM lesson_completion GROUP BY user_id, course_id
)
SELECT u.login, c.title, p.completed_lessons AS stored, x.completed_lessons AS computed, x.total_lessons,
       coalesce(100 * x.completed_lessons / nullif(x.total_lessons, 0), 0) AS percent,
       CASE WHEN c.status <> 'PUBLISHED' THEN 'UNPUBLISHED_COURSE'
            WHEN p.id IS NULL THEN 'MISSING_PROGRESS'
            WHEN p.completed_lessons <> x.completed_lessons THEN 'MISMATCH'
            ELSE 'OK' END AS check_result
FROM computed x JOIN users u ON u.id = x.user_id JOIN courses c ON c.id = x.course_id
LEFT JOIN progress p ON p.user_id = x.user_id AND p.course_id = x.course_id
ORDER BY (c.status <> 'PUBLISHED' OR p.id IS NULL OR p.completed_lessons <> x.completed_lessons) DESC,
         u.login, c.title;

-- 11. Целостность всех шести внешних ключей по всей базе. Норма: все числа равны нулю.
SELECT 'lessons → courses' AS relation, count(*) AS orphans
FROM lessons l LEFT JOIN courses c ON c.id = l.course_id WHERE c.id IS NULL
UNION ALL SELECT 'tasks → lessons', count(*)
FROM tasks t LEFT JOIN lessons l ON l.id = t.lesson_id WHERE l.id IS NULL
UNION ALL SELECT 'attempts → users', count(*)
FROM attempts a LEFT JOIN users u ON u.id = a.user_id WHERE u.id IS NULL
UNION ALL SELECT 'attempts → tasks', count(*)
FROM attempts a LEFT JOIN tasks t ON t.id = a.task_id WHERE t.id IS NULL
UNION ALL SELECT 'progress → users', count(*)
FROM progress p LEFT JOIN users u ON u.id = p.user_id WHERE u.id IS NULL
UNION ALL SELECT 'progress → courses', count(*)
FROM progress p LEFT JOIN courses c ON c.id = p.course_id WHERE c.id IS NULL;

COMMIT;
