package com.revature.lms.course.dto;
import com.revature.lms.course.domain.CourseStatus;

import java.util.HashSet;
import java.util.Set;

public class CreateCourseRequest {
    //defines info being received/sent to the frontend
    private String name;
    private String description;
    private CourseStatus status;
    private Long category;
    private Long trainerId;
    private Set<Long> prerequisites = new HashSet<>();

    public CreateCourseRequest(){

    }

    public CreateCourseRequest(String name, String description, CourseStatus status, Long category, Long trainerId, Set<Long> prerequisites) {
        this.name = name;
        this.description = description;
        this.status = status;
        this.category = category;
        this.trainerId = trainerId;
        this.prerequisites = prerequisites != null
        ? prerequisites : new HashSet<>();
    }

    public CreateCourseRequest(String name, String description, CourseStatus status,
                               Long category, Long trainerId) {
        this(name, description, status, category, trainerId, Set.of());
    }



    public String getCourseName() {
        return name;
    }

    public void setCourseName(String name) {
        this.name = name;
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
        return category;
    }

    public void setCategory(Long category) {
        this.category = category;
    }

    public Long getTrainerId() {
        return trainerId;
    }

    public void setTrainerId(Long trainerId) {
        this.trainerId = trainerId;
    }
    public Set<Long> getPrerequisites() {
        return prerequisites;
    }

    public void setPrerequisites(Set<Long> prerequisites) {
        this.prerequisites = prerequisites != null
                ? prerequisites : new HashSet<>();
    }
}
