package com.revature.lms.course.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "course", schema = "monolith")
public class Course {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "course_id")
    private Long courseId;
    @Column(name = "trainer_id")
    private Long trainerId;
    @Column(name = "name")
    private String courseName;
    @Column(name = "description")
    private String description;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private CourseStatus status;
    @Column(name = "is_active")
    private Boolean active;

    public Course(Long courseId, Long trainerId, String courseName, String description, Category category, CourseStatus status) {
        this.courseId = courseId;
        this.trainerId = trainerId;
        this.courseName = courseName;
        this.description = description;
        this.category = category;
        this.status = status;
    }

    public Course(){
        
    }
//----------------------------------------------------------------------------------------------------------------------
    public Long getCourseId() {
        return courseId;
    }

    public Long getTrainerId() {
        return trainerId;
    }

    public String getCourseName() {
        return courseName;
    }

    public Category getCategory() {
        return category;
    }

    public String getDescription() {
        return description;
    }

    public CourseStatus getStatus() {
        return status;
    }
    public Boolean getActive() {
        return active;
    }
    //----------------------------------------------------------------------------------------------------------------------

    public void setTrainerId(Long trainerId) {
        this.trainerId = trainerId;
    }

    public void setCourseName(String name) {
        this.courseName = name;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setStatus(CourseStatus status) {
        this.status = status;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}
