-- SQL Editor DBeaver: демонстрационные запросы для образования и EXPLAIN.
-- Выполнять целиком в education_platform_test после demo_seed.sql и demo_verify.sql.
-- EXPLAIN ANALYZE исполняет приведённые SELECT, а результаты зависят от состояния базы.
BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY;
-- Использовать активную схему с таблицами Flyway (для этой версии kp_thymeleaf).
SELECT set_config('search_path', format('pg_catalog, %I', current_schema()), true);
DO $guard$
BEGIN
    IF current_database() <> 'education_platform' THEN
        RAISE EXCEPTION 'Запросы рассчитаны на education_platform, текущая база: %', current_database();
    END IF;
    IF NOT EXISTS (SELECT 1 FROM users WHERE login = 'student01')
       OR (SELECT count(*) FROM courses WHERE title = 'Основы SQL') <> 1
       OR NOT EXISTS (
           SELECT 1 FROM attempts a JOIN users u ON u.id = a.user_id
           JOIN tasks t ON t.id = a.task_id JOIN lessons l ON l.id = t.lesson_id
           JOIN courses c ON c.id = l.course_id
           WHERE a.idempotency_key = md5('kodpraktika.test/education/attempt/1')::uuid::text
             AND u.login = 'student01' AND c.title = 'Основы SQL' AND c.status = 'PUBLISHED'
             AND l.order_num = 1 AND t.order_num = 1
       ) THEN
        RAISE EXCEPTION 'Для сравнимых планов сначала выполните demo_seed.sql и demo_verify.sql.';
    END IF;
END;
$guard$;

-- 1. История студента: порядок TrainerService и размер страницы 20.
-- Планировщик может применить idx_attempts_user_history.
EXPLAIN (ANALYZE, BUFFERS)
SELECT a.id, a.task_id, a.submitted_at, a.is_correct, a.submitted_code
FROM attempts a
WHERE a.user_id = (SELECT id FROM users WHERE login = 'student01')
ORDER BY a.submitted_at DESC, a.id DESC
LIMIT 20 OFFSET 0;

-- 2. История по taskId. Позиции 1/1 соответствуют первой попытке выбранного студента.
-- Частичный индекс принятых задач не обслуживает выборку всех вердиктов.
EXPLAIN (ANALYZE, BUFFERS)
SELECT a.id, a.task_id, a.submitted_at, a.is_correct, a.submitted_code
FROM attempts a
WHERE a.user_id = (SELECT id FROM users WHERE login = 'student01')
  AND a.task_id = (
      SELECT t.id FROM tasks t JOIN lessons l ON l.id = t.lesson_id
      JOIN courses c ON c.id = l.course_id
      WHERE c.title = 'Основы SQL' AND l.order_num = 1 AND t.order_num = 1
  )
ORDER BY a.submitted_at DESC, a.id DESC
LIMIT 20 OFFSET 0;

-- 3. Количество попыток для пагинации с фильтром по задаче и без.
SELECT count(*) AS total,
       count(*) FILTER (WHERE a.task_id = (
           SELECT t.id FROM tasks t JOIN lessons l ON l.id = t.lesson_id
           JOIN courses c ON c.id = l.course_id
           WHERE c.title = 'Основы SQL' AND l.order_num = 1 AND t.order_num = 1
       )) AS task_total
FROM attempts a WHERE a.user_id = (SELECT id FROM users WHERE login = 'student01');

-- 4. Соотношение правильных и неправильных попыток по языку.
SELECT t.language, count(*) AS attempts,
       count(*) FILTER (WHERE a.is_correct) AS accepted,
       count(*) FILTER (WHERE NOT a.is_correct) AS incorrect,
       round(100.0 * count(*) FILTER (WHERE a.is_correct) / count(*), 2) AS accepted_percent
FROM attempts a JOIN tasks t ON t.id = a.task_id
WHERE a.idempotency_key IN (SELECT md5('kodpraktika.test/education/attempt/' || n)::uuid::text FROM generate_series(1, 600) AS series(n))
GROUP BY t.language ORDER BY t.language;

-- 5. Опубликованные курсы с количеством уроков, включая курсы без уроков.
SELECT c.id, c.title, count(l.id) AS lesson_count
FROM courses c LEFT JOIN lessons l ON l.course_id = c.id
WHERE c.status = 'PUBLISHED'
GROUP BY c.id, c.title ORDER BY c.id;

-- 6. Задания выбранного курса в порядке уроков и задач.
SELECT c.id AS course_id, l.order_num AS lesson_order, l.title, t.id AS task_id,
       t.order_num AS task_order, t.language, t.difficulty
FROM courses c JOIN lessons l ON l.course_id = c.id JOIN tasks t ON t.lesson_id = l.id
WHERE c.title = 'Основы SQL' AND c.status = 'PUBLISHED'
ORDER BY l.order_num, t.order_num;

-- 7. Активность студентов по дням в UTC.
SELECT (a.submitted_at AT TIME ZONE 'UTC')::date AS utc_day,
       count(DISTINCT a.user_id) AS active_students, count(*) AS attempts,
       count(DISTINCT a.task_id) AS distinct_tasks
FROM attempts a JOIN users u ON u.id = a.user_id
WHERE u.role = 'STUDENT' AND a.idempotency_key IN (SELECT md5('kodpraktika.test/education/attempt/' || n)::uuid::text FROM generate_series(1, 600) AS series(n))
GROUP BY utc_day ORDER BY utc_day;

-- 8. Сохранённый прогресс студента. Если строки progress ещё нет, значение равно нулю.
SELECT c.id, c.title, coalesce(p.completed_lessons, 0) AS completed_lessons,
       count(l.id) AS total_lessons,
       coalesce(100 * coalesce(p.completed_lessons, 0) / nullif(count(l.id), 0), 0) AS percent
FROM users u CROSS JOIN courses c
LEFT JOIN progress p ON p.user_id = u.id AND p.course_id = c.id
LEFT JOIN lessons l ON l.course_id = c.id
WHERE u.login = 'student01' AND c.status = 'PUBLISHED'
GROUP BY c.id, c.title, p.completed_lessons ORDER BY c.id;

-- 9. Сводка по курсам и типам сложности с итогом по курсу.
SELECT c.title, coalesce(t.difficulty, 'TOTAL') AS difficulty,
       count(DISTINCT a.user_id) AS students, count(*) AS attempts,
       count(DISTINCT (a.user_id, a.task_id)) FILTER (WHERE a.is_correct) AS accepted_student_tasks
FROM attempts a JOIN tasks t ON t.id = a.task_id
JOIN lessons l ON l.id = t.lesson_id JOIN courses c ON c.id = l.course_id
WHERE a.idempotency_key IN (SELECT md5('kodpraktika.test/education/attempt/' || n)::uuid::text FROM generate_series(1, 600) AS series(n))
GROUP BY GROUPING SETS ((c.title, t.difficulty), (c.title))
ORDER BY c.title, GROUPING(t.difficulty), difficulty;

-- 10. CTE как в ProgressRepository. DISTINCT нейтрализует повторные успехи.
-- Возможный индекс: idx_attempts_user_accepted_task.
EXPLAIN (ANALYZE, BUFFERS)
WITH course_tasks AS (
    SELECT l.id AS lesson_id, l.order_num, t.id AS task_id
    FROM courses c JOIN lessons l ON l.course_id = c.id LEFT JOIN tasks t ON t.lesson_id = l.id
    WHERE c.title = 'Основы SQL' AND c.status = 'PUBLISHED'
), accepted_tasks AS (
    SELECT DISTINCT a.task_id
    FROM attempts a JOIN course_tasks ct ON ct.task_id = a.task_id
    WHERE a.user_id = (SELECT id FROM users WHERE login = 'student01') AND a.is_correct
), lesson_completion AS (
    SELECT ct.lesson_id, ct.order_num,
           count(ct.task_id) > 0 AND count(ct.task_id) = count(a.task_id) AS completed
    FROM course_tasks ct LEFT JOIN accepted_tasks a ON a.task_id = ct.task_id
    GROUP BY ct.lesson_id, ct.order_num
)
SELECT c.id AS course_id, lc.lesson_id, coalesce(lc.completed, false) AS completed,
       count(lc.lesson_id) OVER () AS total_lessons,
       count(*) FILTER (WHERE lc.completed) OVER () AS computed_lessons,
       coalesce(p.completed_lessons, 0) AS stored_lessons
FROM courses c LEFT JOIN lesson_completion lc ON true
LEFT JOIN progress p ON p.course_id = c.id
  AND p.user_id = (SELECT id FROM users WHERE login = 'student01')
WHERE c.title = 'Основы SQL' AND c.status = 'PUBLISHED'
ORDER BY lc.order_num, lc.lesson_id;

-- 11. Эквивалент без CTE для того же студента и курса.
-- Для сверки результатов выполните отдельно два SELECT без строки EXPLAIN.
EXPLAIN (ANALYZE, BUFFERS)
SELECT c.id AS course_id, lc.lesson_id, coalesce(lc.completed, false) AS completed,
       count(lc.lesson_id) OVER () AS total_lessons,
       count(*) FILTER (WHERE lc.completed) OVER () AS computed_lessons,
       coalesce(p.completed_lessons, 0) AS stored_lessons
FROM courses c
LEFT JOIN LATERAL (
    SELECT l.id AS lesson_id, l.order_num,
           count(t.id) > 0 AND count(t.id) = count(t.id) FILTER (WHERE EXISTS (
               SELECT 1 FROM attempts a
               WHERE a.task_id = t.id AND a.is_correct
                 AND a.user_id = (SELECT id FROM users WHERE login = 'student01')
           )) AS completed
    FROM lessons l LEFT JOIN tasks t ON t.lesson_id = l.id
    WHERE l.course_id = c.id
    GROUP BY l.id, l.order_num
) lc ON true
LEFT JOIN progress p ON p.course_id = c.id
  AND p.user_id = (SELECT id FROM users WHERE login = 'student01')
WHERE c.title = 'Основы SQL' AND c.status = 'PUBLISHED'
ORDER BY lc.order_num, lc.lesson_id;

-- 12. Сравнение запроса 1 при отключённом предпочтении индексных сканирований.
-- Параметры SET LOCAL действуют только до завершения этой транзакции.
SET LOCAL enable_indexscan = off;
SET LOCAL enable_indexonlyscan = off;
SET LOCAL enable_bitmapscan = off;

EXPLAIN (ANALYZE, BUFFERS)
SELECT a.id, a.task_id, a.submitted_at, a.is_correct, a.submitted_code
FROM attempts a
WHERE a.user_id = (SELECT id FROM users WHERE login = 'student01')
ORDER BY a.submitted_at DESC, a.id DESC
LIMIT 20 OFFSET 0;

COMMIT;
