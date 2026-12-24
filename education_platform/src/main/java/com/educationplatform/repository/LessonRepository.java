package com.educationplatform.repository;

import com.educationplatform.entity.CourseStatus;
import com.educationplatform.entity.Lesson;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LessonRepository extends JpaRepository<Lesson, Long> {

    List<Lesson> findByCourseIdOrderByOrderNum(Long courseId);

    Optional<Lesson> findByIdAndCourseStatus(Long id, CourseStatus status);

    @Query("select l.course.id from Lesson l where l.id = :id")
    Optional<Long> findCourseIdById(@Param("id") Long id);
}
