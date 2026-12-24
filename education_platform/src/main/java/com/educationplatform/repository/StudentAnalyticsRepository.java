package com.educationplatform.repository;

import java.sql.Types;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class StudentAnalyticsRepository {
    private final JdbcClient jdbc;

    public StudentAnalyticsRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // Only the detail query restricts students to one ID. Count all tasks before
    // joining attempts so that an unattempted task still prevents lesson completion.
    private static final String RESULTS = """
            WITH students AS (
                SELECT id FROM users WHERE role = 'STUDENT' %s
            ), lessons_size AS (
                SELECT l.course_id, l.id, count(t.id) AS tasks
                FROM courses c JOIN lessons l ON l.course_id = c.id
                LEFT JOIN tasks t ON t.lesson_id = l.id
                WHERE c.status = 'PUBLISHED'
                GROUP BY l.course_id, l.id
            ), catalog AS (
                SELECT c.id, c.title, count(l.id) AS lessons, coalesce(sum(l.tasks),0) AS tasks
                FROM courses c LEFT JOIN lessons_size l ON l.course_id = c.id
                WHERE c.status = 'PUBLISHED' GROUP BY c.id
            ), activity AS (
                SELECT a.user_id, l.course_id, l.id, l.tasks,
                       count(*) FILTER (WHERE a.is_correct) AS correct,
                       count(*) FILTER (WHERE NOT a.is_correct) AS incorrect,
                       count(DISTINCT a.task_id) FILTER (WHERE a.is_correct) AS solved
                FROM attempts a JOIN students s ON s.id = a.user_id
                JOIN tasks t ON t.id = a.task_id JOIN lessons_size l ON l.id = t.lesson_id
                GROUP BY a.user_id, l.course_id, l.id, l.tasks
            ), computed AS (
                SELECT user_id, course_id, sum(correct) AS correct, sum(incorrect) AS incorrect,
                       sum(solved) AS solved, count(*) FILTER (WHERE tasks > 0 AND solved = tasks) AS done
                FROM activity GROUP BY user_id, course_id
            ), stored AS (
                SELECT p.user_id, p.course_id, p.completed_lessons
                FROM progress p JOIN students s ON s.id = p.user_id JOIN catalog c ON c.id = p.course_id
            ), results AS (
                SELECT user_id, course_id, correct, incorrect, solved, done,
                       coalesce(done,0) <> coalesce(completed_lessons,0) AS mismatch
                FROM computed FULL JOIN stored USING (user_id, course_id)
            )
            """;

    public enum Activity { ALL, WITH_ATTEMPTS, WITHOUT_ATTEMPTS, COMPLETED }

    public record StudentRow(long total, long started, long completions, boolean mismatch, long matched,
                             Long studentId, String login, String fullName, long correct, long incorrect, long finished) {}

    public List<StudentRow> students(long offset, int size, Long studentId, String search, Activity activity) {
        return jdbc.sql(RESULTS.formatted("") + """
                , totals AS (
                    SELECT s.id, coalesce(sum(r.correct),0) AS correct, coalesce(sum(r.incorrect),0) AS incorrect,
                           count(*) FILTER (WHERE c.lessons > 0 AND r.done = c.lessons) AS finished,
                           bool_or(r.mismatch) AS mismatch
                    FROM students s LEFT JOIN results r ON r.user_id = s.id
                    LEFT JOIN catalog c ON c.id = r.course_id GROUP BY s.id
                ), filtered AS (
                    SELECT t.*, u.login, u.full_name
                    FROM totals t JOIN users u ON u.id = t.id
                    WHERE (:studentId IS NULL OR t.id = :studentId)
                      AND (CAST(:search AS varchar) IS NULL OR u.login = :search
                           OR strpos(translate(u.full_name,
                               'ABCDEFGHIJKLMNOPQRSTUVWXYZАБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ',
                               'abcdefghijklmnopqrstuvwxyzабвгдеёжзийклмнопрстуфхцчшщъыьэюя'), :search) > 0)
                      AND CASE :activity
                            WHEN 'ALL' THEN true
                            WHEN 'WITH_ATTEMPTS' THEN correct + incorrect > 0
                            WHEN 'WITHOUT_ATTEMPTS' THEN correct + incorrect = 0
                            WHEN 'COMPLETED' THEN finished > 0
                            ELSE false END
                )
                SELECT summary.*, (SELECT count(*) FROM filtered) AS matched,
                       p.id AS student_id, p.login, p.full_name, coalesce(p.correct,0) AS correct,
                       coalesce(p.incorrect,0) AS incorrect, coalesce(p.finished,0) AS finished
                FROM (SELECT count(*) AS total, count(*) FILTER (WHERE correct + incorrect > 0) AS started,
                             coalesce(sum(finished),0) AS completions, coalesce(bool_or(mismatch),false) AS mismatch
                      FROM totals) summary
                LEFT JOIN (SELECT * FROM filtered ORDER BY id DESC LIMIT :size OFFSET :offset) p ON true
                ORDER BY p.id DESC
                """).param("studentId", studentId, Types.BIGINT).param("search", search, Types.VARCHAR)
                .param("activity", activity.name()).param("size", size).param("offset", offset).query(StudentRow.class).list();
    }

    public record CourseRow(long total, boolean mismatch, Long courseId, String title, long correct,
                            long incorrect, long solved, long tasks, long done, long lessons) {}

    public List<CourseRow> courses(long studentId, long offset, int size) {
        // No student yields no rows. An empty page still has one row with a null course ID.
        return jdbc.sql(RESULTS.formatted("AND id = :studentId") + """
                SELECT (SELECT count(*) FROM catalog) AS total,
                       EXISTS (SELECT 1 FROM results WHERE mismatch) AS mismatch,
                       c.id AS course_id, c.title, coalesce(r.correct,0) AS correct,
                       coalesce(r.incorrect,0) AS incorrect, coalesce(r.solved,0) AS solved,
                       coalesce(c.tasks,0) AS tasks, coalesce(r.done,0) AS done, coalesce(c.lessons,0) AS lessons
                FROM students s
                LEFT JOIN (SELECT * FROM catalog ORDER BY id LIMIT :size OFFSET :offset) c ON true
                LEFT JOIN results r ON r.course_id = c.id AND r.user_id = s.id
                ORDER BY c.id
                """).param("studentId", studentId).param("size", size).param("offset", offset)
                .query(CourseRow.class).list();
    }
}
