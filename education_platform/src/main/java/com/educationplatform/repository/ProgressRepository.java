package com.educationplatform.repository;

import com.educationplatform.entity.Progress;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProgressRepository extends JpaRepository<Progress, Long> {

    Optional<Progress> findByUserIdAndCourseId(long userId, long courseId);

    // Both the lesson breakdown and stored summary use the snapshot of this statement.
    @Query(value = """
            WITH course_tasks AS (
                SELECT l.id AS lesson_id, l.order_num, t.id AS task_id
                FROM courses c
                JOIN lessons l ON l.course_id = c.id
                LEFT JOIN tasks t ON t.lesson_id = l.id
                WHERE c.id = :courseId AND c.status = 'PUBLISHED'
            ), accepted_tasks AS (
                SELECT DISTINCT a.task_id
                FROM attempts a
                JOIN course_tasks ct ON ct.task_id = a.task_id
                WHERE a.user_id = :userId AND a.is_correct
            ), lesson_completion AS (
                SELECT ct.lesson_id, ct.order_num,
                       COUNT(ct.task_id) > 0 AND COUNT(ct.task_id) = COUNT(accepted.task_id) AS completed
                FROM course_tasks ct
                LEFT JOIN accepted_tasks accepted ON accepted.task_id = ct.task_id
                GROUP BY ct.lesson_id, ct.order_num
            )
            SELECT c.id AS "courseId", lc.lesson_id AS "lessonId",
                   COALESCE(lc.completed, false) AS completed,
                   CAST(COUNT(lc.lesson_id) OVER () AS integer) AS "totalLessons",
                   CAST(COUNT(*) FILTER (WHERE lc.completed) OVER () AS integer) AS "computedLessons",
                   COALESCE(p.completed_lessons, 0) AS "storedLessons"
            FROM courses c
            LEFT JOIN lesson_completion lc ON true
            LEFT JOIN progress p ON p.course_id = c.id AND p.user_id = :userId
            WHERE c.id = :courseId AND c.status = 'PUBLISHED'
            ORDER BY lc.order_num, lc.lesson_id
            """, nativeQuery = true)
    List<CourseProgressRow> courseProgress(@Param("userId") long userId, @Param("courseId") long courseId);

    interface CourseProgressRow {
        Long getCourseId();
        Long getLessonId();
        boolean getCompleted();
        int getTotalLessons();
        int getComputedLessons();
        int getStoredLessons();
    }
}
