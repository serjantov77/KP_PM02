package com.educationplatform.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "lessons")
public class Lesson {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(name = "title", nullable = false, length = 160)
    private String title;

    @Column(name = "order_num", nullable = false)
    private int orderNum;

    @Column(name = "theory_text", nullable = false, columnDefinition = "text")
    private String theoryText;

    protected Lesson() {
    }

    public Lesson(Course course, String title, int orderNum, String theoryText) {
        this.course = course;
        edit(title, orderNum, theoryText);
    }

    public void edit(String title, int orderNum, String theoryText) {
        this.title = title;
        this.orderNum = orderNum;
        this.theoryText = theoryText;
    }

    public Long getId() {
        return id;
    }

    public Course getCourse() {
        return course;
    }

    public String getTitle() {
        return title;
    }

    public int getOrderNum() {
        return orderNum;
    }

    public String getTheoryText() {
        return theoryText;
    }
}
