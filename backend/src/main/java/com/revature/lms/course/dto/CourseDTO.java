package com.revature.lms.course.dto;


import com.revature.lms.course.domain.Category;
import com.revature.lms.course.domain.CourseStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

public class CourseDTO {
//defines info being received/sent to the frontend

    private Long courseId;
    private String courseName;
    private String description;
    private CourseStatus status;
    private Long categoryId;
    private String categoryName;
    private Long trainerId;
    private Set<Long> prerequisites = Set.of();




    public CourseDTO() {
    }

    public CourseDTO(Long courseId, String courseName, String description, CourseStatus status, Long trainerId, Long categoryId, String categoryName, Set<Long> prerequisites) {
        this.courseId = courseId;
        this.courseName = courseName;
        this.description = description;
        this.status = status;
        this.trainerId = trainerId;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.prerequisites = prerequisites;
    }

    public CourseDTO(Long courseId, String courseName, String description, CourseStatus status,
                     Long trainerId, Long categoryId, String categoryName) {
        this(courseId, courseName, description, status, trainerId, categoryId, categoryName, Set.of());
    }

    public Long getCourseId() {
        return courseId;
    }

    public void setCourseId(Long courseId) {
        this.courseId = courseId;
    }

    public String getCourseName() {
        return courseName;
    }

    public void setCourseName(String courseName) {
        this.courseName = courseName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public CourseStatus getStatus() {
        return status;
    }

    public void setStatus(CourseStatus status) {
        this.status = status;
    }

    public Long getCategory() {
        return categoryId;
    }

    public void setCategory(Long categoryId) {
        this.categoryId = categoryId;
    }

    public Long getTrainerId() {
        return trainerId;
    }

    public void setTrainerId(Long trainerId) {
        this.trainerId = trainerId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public Set<Long> getPrerequisites() {
        return prerequisites;
    }
}
