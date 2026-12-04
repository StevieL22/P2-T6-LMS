
package com.revature.lms.course.service;

import com.revature.lms.common.exception.CourseExistsException;
import com.revature.lms.course.domain.Course;
import com.revature.lms.course.domain.Category;
import com.revature.lms.course.domain.CourseStatus;
import com.revature.lms.course.dto.CourseDTO;
import com.revature.lms.course.dto.CreateCourseRequest;
import com.revature.lms.course.dto.UpdateCourseRequest;
import com.revature.lms.course.repository.CategoryRepository;
import com.revature.lms.course.repository.CourseRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CourseService {

    private final CourseRepository repository;
    private final CategoryRepository categoryRepository;

    public CourseService(CourseRepository repository, CategoryRepository categoryRepository) {
        this.repository = repository;
        this.categoryRepository = categoryRepository;
    }
    @Transactional
    public CourseDTO addCourse(CreateCourseRequest request) {

        Category category = categoryRepository.findById(request.getCategory())
                .orElseThrow(() ->
                        new RuntimeException("Category not found"));

        Course course = new Course();
        String courseName = request.getCourseName().trim();

        if (repository.existsByTrainerIdAndCourseNameIgnoreCase(
                request.getTrainerId(), courseName)) {
            throw new CourseExistsException(
                    "You already have a course with this name."
            );
        }

        course.setCourseName(courseName);
        course.setDescription(request.getDescription());
        course.setStatus(request.getStatus());
        course.setTrainerId(request.getTrainerId());
        course.setCategory(category);

        Course savedCourse = repository.save(course);

        return new CourseDTO(
                savedCourse.getCourseId(),
                savedCourse.getCourseName(),
                savedCourse.getDescription(),
                savedCourse.getStatus(),
                savedCourse.getTrainerId(),
                savedCourse.getCategory().getId(),
                savedCourse.getCategory().getName()
        );
    }

    public Course getCourse(Long id) {
        return repository.findById(id).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<CourseDTO> getAllCourses() {
        return repository.findAll()
                .stream()
                .map(course -> {

                    Category category = course.getCategory();

                    return new CourseDTO(
                            course.getCourseId(),
                            course.getCourseName(),
                            course.getDescription(),
                            course.getStatus(),
                            course.getTrainerId(),
                            category != null ? category.getId() : null,
                            category != null ? category.getName() : null
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CourseDTO> getCoursesByTrainer(Long trainerId) {

        return repository.findByTrainerId(trainerId)
                .stream()
                .map(course -> {
                    Category category = course.getCategory();

                    return new CourseDTO(
                            course.getCourseId(),
                            course.getCourseName(),
                            course.getDescription(),
                            course.getStatus(),
                            course.getTrainerId(),
                            category != null ? category.getId() : null,
                            category != null ? category.getName() : null

                    );
                }).toList();
    }

    @Transactional
    public CourseDTO updateCourse(Long id, UpdateCourseRequest request) {
        Course course = repository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Course Not Found with ID: " + id
                        ));
        String courseName = request.getCourseName().trim();

        if (repository.existsByTrainerIdAndCourseNameIgnoreCaseAndCourseIdNot(
                course.getTrainerId(), courseName, id)) {
            throw new CourseExistsException(
                    "You already have a course with this name."
            );
        }
        course.setCourseName(courseName);
        course.setDescription(request.getDescription());
        course.setStatus(CourseStatus.valueOf(request.getStatus()));

        Category category = categoryRepository.findById(request.getCategory())
                .orElseThrow(() ->
                        new RuntimeException("Category Not Found"));

        course.setCategory(category);
        Course updatedCourse = repository.save(course);

        return new CourseDTO(
                updatedCourse.getCourseId(),
                updatedCourse.getCourseName(),
                updatedCourse.getDescription(),
                updatedCourse.getStatus(),
                updatedCourse.getTrainerId(),
                updatedCourse.getCategory().getId(),
                updatedCourse.getCategory().getName()
        );
    }
}

