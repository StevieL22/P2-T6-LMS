package com.revature.lms.course.domain;

import jakarta.persistence.*;

import java.util.HashSet;
import java.util.Set;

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

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "course_prerequisite",
            schema = "monolith",
            joinColumns = @JoinColumn(name = "course_id"),
            inverseJoinColumns = @JoinColumn(name = "prerequisite_course_id")
    )
    private Set<Course> prerequisites = new HashSet<>();

    public Course(Long trainerId, String courseName, String description, Category category, CourseStatus status, Set<Course> prerequisites) {
        this.trainerId = trainerId;
        this.courseName = courseName;
        this.description = description;
        this.category = category;
        this.status = status;
        this.prerequisites = prerequisites;
    }

    public Course(Long courseId, Long trainerId, String courseName, String description,
                  Category category, CourseStatus status) {
        this.courseId = courseId;
        this.trainerId = trainerId;
        this.courseName = courseName;
        this.description = description;
        this.category = category;
        this.status = status;
    }

    public void addPrerequisite(Course course) {
        this.prerequisites.add(course);
    }

    public void removePrerequisite(Course course) {
        this.prerequisites.remove(course);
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

    public Set<Course> getPrerequisites() {
        return prerequisites;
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

    public void setPrerequisites(Set<Course> prerequisites) {
        this.prerequisites = prerequisites;
    }
}
