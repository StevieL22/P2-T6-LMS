package com.revature.lms.course.repository;


import com.revature.lms.course.domain.Course;
import com.revature.lms.course.domain.CourseStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
//used to retrieve/save data in db


public interface CourseRepository extends JpaRepository<Course, Long> {


    List<Course> findByTrainerId(Long trainerId);


    List<Course> findByCategory_Id(Long categoryId);


    List<Course> findByStatus(CourseStatus status);

    boolean existsById(
            Long id
    );

    boolean existsByTrainerIdAndCourseNameIgnoreCase(
            Long trainerId,
            String courseName
    );
    boolean existsByTrainerIdAndCourseNameIgnoreCaseAndCourseIdNot(
            Long trainerId,
            String courseName,
            Long courseId
    );
}
