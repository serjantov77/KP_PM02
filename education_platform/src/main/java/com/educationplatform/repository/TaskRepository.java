package com.educationplatform.repository;

import com.educationplatform.entity.CourseStatus;
import com.educationplatform.entity.Task;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByLessonIdOrderByOrderNum(Long lessonId);

    List<Task> findByLessonCourseId(Long courseId);

    Optional<Task> findByIdAndLessonCourseStatus(Long id, CourseStatus status);

    @Query("select t.lesson.course.id from Task t where t.id = :id")
    Optional<Long> findCourseIdById(@Param("id") Long id);
}
