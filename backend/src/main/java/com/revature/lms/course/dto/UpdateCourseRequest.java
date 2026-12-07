package com.revature.lms.course.dto;

import java.util.HashSet;
import java.util.Set;

public class UpdateCourseRequest {
    //defines info being received/sent to the frontend
    private String courseName;
    private String description;
    private String status;
    private Long category;
    private Set<Long> prerequisites = new HashSet<>();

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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getCategory() {
        return category;
    }

    public void setCategory(Long category) {
        this.category = category;
    }

    public Set<Long> getPrerequisites() {
        return prerequisites;
    }

    public void setPrerequisites(Set<Long> prerequisites) {
        this.prerequisites = prerequisites != null
                ? prerequisites : new HashSet<>();
    }
}
