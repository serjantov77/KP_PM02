package com.educationplatform.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    @Column(name = "order_num", nullable = false)
    private int orderNum;

    @Enumerated(EnumType.STRING)
    @Column(name = "language", nullable = false, length = 8)
    private TaskLanguage language;

    @Column(name = "description", nullable = false, columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty", nullable = false, length = 16)
    private TaskDifficulty difficulty;

    @Column(name = "reference_answer", nullable = false, columnDefinition = "text")
    private String referenceAnswer;

    protected Task() {
    }

    public Task(Lesson lesson, int orderNum, TaskLanguage language, String description,
                TaskDifficulty difficulty, String referenceAnswer) {
        this.lesson = lesson;
        edit(orderNum, language, description, difficulty, referenceAnswer);
    }

    public void edit(int orderNum, TaskLanguage language, String description,
                     TaskDifficulty difficulty, String referenceAnswer) {
        this.orderNum = orderNum;
        this.language = language;
        this.description = description;
        this.difficulty = difficulty;
        this.referenceAnswer = referenceAnswer;
    }

    public Long getId() {
        return id;
    }

    public Lesson getLesson() {
        return lesson;
    }

    public int getOrderNum() {
        return orderNum;
    }

    public TaskLanguage getLanguage() {
        return language;
    }

    public String getDescription() {
        return description;
    }

    public TaskDifficulty getDifficulty() {
        return difficulty;
    }

    public String getReferenceAnswer() {
        return referenceAnswer;
    }
}
