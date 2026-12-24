package com.educationplatform.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "attempts")
public class Attempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @Column(name = "submitted_code", nullable = false, columnDefinition = "text")
    private String submittedCode;

    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    @Column(name = "submitted_at", nullable = false, columnDefinition = "timestamptz")
    private Instant submittedAt;

    // The request boundary supplies canonical UUID text. Null denotes an ordinary submission.
    @Column(name = "idempotency_key", length = 36)
    private String idempotencyKey;

    protected Attempt() {
    }

    public Attempt(User user, Task task, String submittedCode, boolean correct,
                   Instant submittedAt, String idempotencyKey) {
        this.user = user;
        this.task = task;
        this.submittedCode = submittedCode;
        this.correct = correct;
        this.submittedAt = submittedAt;
        this.idempotencyKey = idempotencyKey;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Task getTask() {
        return task;
    }

    public String getSubmittedCode() {
        return submittedCode;
    }

    public boolean isCorrect() {
        return correct;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }
}
