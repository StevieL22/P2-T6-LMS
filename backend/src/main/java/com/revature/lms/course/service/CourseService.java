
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
import com.revature.lms.identity.application.service.UserRoleService;
import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.identity.exception.ResourceNotFoundException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CourseService {

    private final CourseRepository repository;
    private final CategoryRepository categoryRepository;
    private final UserRoleService userRoleService;

    public CourseService(
            CourseRepository repository,
            CategoryRepository categoryRepository,
            UserRoleService userRoleService) {
        this.repository = repository;
        this.categoryRepository = categoryRepository;
        this.userRoleService = userRoleService;
    }

    @Transactional
    public CourseDTO addCourse(CreateCourseRequest request, long actorId, boolean admin) {
        Long trainerId = admin ? request.getTrainerId() : actorId;
        if (trainerId == null) {
            throw new IllegalArgumentException("A trainer must be selected.");
        }
        if (admin && userRoleService.getRoleForUser(trainerId) != RoleName.TRAINER) {
            throw new IllegalArgumentException("Courses must be assigned to a trainer.");
        }

        Category category = categoryRepository.findById(request.getCategory())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Category not found: " + request.getCategory()));

        Course course = new Course();
        String courseName = request.getCourseName().trim();

        if (repository.existsByTrainerIdAndCourseNameIgnoreCase(trainerId, courseName)) {
            throw new CourseExistsException(
                    "You already have a course with this name."
            );
        }

        course.setCourseName(courseName);
        course.setDescription(request.getDescription());
        course.setStatus(request.getStatus());
        course.setActive(request.getStatus() != CourseStatus.ARCHIVED);
        course.setTrainerId(trainerId);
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

    @Transactional(readOnly = true)
    public CourseDTO getCourse(Long id) {
        Course course = repository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Course not found with ID: " + id));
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
    public List<CourseDTO> getCoursesByTrainer(Long trainerId, long actorId, boolean admin) {
        if (!admin && trainerId != actorId) {
            throw new AccessDeniedException("Trainers may only view their own courses.");
        }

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
    public CourseDTO updateCourse(Long id, UpdateCourseRequest request, long actorId, boolean admin) {
        Course course = repository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Course not found with ID: " + id));
        if (!admin && !course.getTrainerId().equals(actorId)) {
            throw new AccessDeniedException("Trainers may only update their own courses.");
        }
        String courseName = request.getCourseName().trim();

        if (repository.existsByTrainerIdAndCourseNameIgnoreCaseAndCourseIdNot(
                course.getTrainerId(), courseName, id)) {
            throw new CourseExistsException(
                    "You already have a course with this name."
            );
        }
        course.setCourseName(courseName);
        course.setDescription(request.getDescription());
        CourseStatus status = CourseStatus.valueOf(request.getStatus());
        course.setStatus(status);
        course.setActive(status != CourseStatus.ARCHIVED);

        Category category = categoryRepository.findById(request.getCategory())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Category not found: " + request.getCategory()));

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

