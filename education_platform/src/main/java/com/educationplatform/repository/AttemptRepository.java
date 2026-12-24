package com.educationplatform.repository;

import com.educationplatform.entity.Attempt;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {

    Optional<Attempt> findByUserIdAndIdempotencyKey(long userId, String idempotencyKey);

    @EntityGraph(attributePaths = "task.lesson")
    Page<Attempt> findByUserId(long userId, Pageable pageable);

    @EntityGraph(attributePaths = "task.lesson")
    Page<Attempt> findByUserIdAndTaskId(long userId, long taskId, Pageable pageable);
}
