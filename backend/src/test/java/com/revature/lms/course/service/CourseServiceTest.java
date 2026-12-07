package com.revature.lms.course.service;

import com.revature.lms.common.exception.CourseExistsException;
import com.revature.lms.course.domain.Category;
import com.revature.lms.course.domain.Course;
import com.revature.lms.course.domain.CourseStatus;
import com.revature.lms.course.dto.CourseDTO;
import com.revature.lms.course.dto.CreateCourseRequest;
import com.revature.lms.course.dto.UpdateCourseRequest;
import com.revature.lms.course.repository.CategoryRepository;
import com.revature.lms.course.repository.CourseRepository;
import com.revature.lms.identity.application.service.UserRoleService;
import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.identity.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    @Mock private CourseRepository courseRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private UserRoleService userRoleService;
    @InjectMocks private CourseService courseService;

    private Category category;

    @BeforeEach
    void setUp() {
        category = new Category("Java", "Java fundamentals");
        category.setId(7L);
    }

    @Test
    void addCourseCreatesCourseAndReturnsDto() {
        CreateCourseRequest request = new CreateCourseRequest(
                "  Java Basics  ", "Intro course", CourseStatus.AVAILABLE, 7L, 999L);
        when(categoryRepository.findById(7L)).thenReturn(Optional.of(category));
        when(courseRepository.existsByTrainerIdAndCourseNameIgnoreCase(21L, "Java Basics"))
                .thenReturn(false);
        when(courseRepository.save(any(Course.class))).thenAnswer(invocation -> {
            Course saved = invocation.getArgument(0);
            // Simulate the identifier assigned by the database.
            Course result = new Course(101L, saved.getTrainerId(), saved.getCourseName(),
                    saved.getDescription(), saved.getCategory(), saved.getStatus());
            return result;
        });

        CourseDTO result = courseService.addCourse(request, 21L, false);

        assertEquals(101L, result.getCourseId());
        assertEquals("Java Basics", result.getCourseName());
        assertEquals("Intro course", result.getDescription());
        assertEquals(CourseStatus.AVAILABLE, result.getStatus());
        assertEquals(21L, result.getTrainerId());
        assertEquals(7L, result.getCategory());
        assertEquals("Java", result.getCategoryName());
        verify(courseRepository).save(any(Course.class));
    }

    @Test
    void addCourseThrowsWhenCategoryDoesNotExist() {
        CreateCourseRequest request = new CreateCourseRequest(
                "Java", "Description", CourseStatus.DRAFT, 99L, 21L);
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> courseService.addCourse(request, 21L, false));

        assertEquals("Category not found: 99", exception.getMessage());
        verify(courseRepository, never()).save(any());
    }

    @Test
    void addCourseRejectsDuplicateNameForSameTrainer() {
        CreateCourseRequest request = new CreateCourseRequest(
                "Java", "Description", CourseStatus.AVAILABLE, 7L, 21L);
        when(categoryRepository.findById(7L)).thenReturn(Optional.of(category));
        when(courseRepository.existsByTrainerIdAndCourseNameIgnoreCase(21L, "Java"))
                .thenReturn(true);

        CourseExistsException exception = assertThrows(CourseExistsException.class,
                () -> courseService.addCourse(request, 21L, false));

        assertEquals("You already have a course with this name.", exception.getMessage());
        verify(courseRepository, never()).save(any());
    }

    @Test
    void getCourseReturnsDtoWhenFound() {
        Course course = new Course(5L, 21L, "Java", "Description", category,
                CourseStatus.AVAILABLE);
        when(courseRepository.findById(5L)).thenReturn(Optional.of(course));

        CourseDTO result = courseService.getCourse(5L);

        assertEquals(5L, result.getCourseId());
        assertEquals("Java", result.getCourseName());
        assertEquals(7L, result.getCategory());
        assertEquals("Java", result.getCategoryName());
        assertTrue(result.getPrerequisites().isEmpty());
    }

    @Test
    void getCourseThrowsWhenMissing() {
        when(courseRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> courseService.getCourse(404L));
    }

    @Test
    void getAllCoursesMapsCategoryFields() {
        Course withCategory = new Course(1L, 21L, "Java", "Description", category,
                CourseStatus.AVAILABLE);
        Course withoutCategory = new Course(2L, 22L, "SQL", "Database", null,
                CourseStatus.DRAFT);
        when(courseRepository.findAll()).thenReturn(List.of(withCategory, withoutCategory));

        List<CourseDTO> result = courseService.getAllCourses();

        assertEquals(2, result.size());
        assertEquals(7L, result.get(0).getCategory());
        assertEquals("Java", result.get(0).getCategoryName());
        assertNull(result.get(1).getCategory());
        assertNull(result.get(1).getCategoryName());
    }

    @Test
    void getAllCoursesReturnsEmptyListWhenNoCoursesExist() {
        when(courseRepository.findAll()).thenReturn(List.of());

        assertTrue(courseService.getAllCourses().isEmpty());
    }

    @Test
    void getCoursesByTrainerMapsCoursesAndNullableCategory() {
        Course course = new Course(3L, 21L, "Spring", "Spring basics", category,
                CourseStatus.AVAILABLE);
        when(courseRepository.findByTrainerId(21L)).thenReturn(List.of(course));

        List<CourseDTO> result = courseService.getCoursesByTrainer(21L, 21L, false);

        assertEquals(1, result.size());
        assertEquals(21L, result.get(0).getTrainerId());
        assertEquals("Spring", result.get(0).getCourseName());
        assertEquals("Java", result.get(0).getCategoryName());
    }

    @Test
    void getCoursesByTrainerHandlesCourseWithoutCategory() {
        Course course = new Course(6L, 21L, "Uncategorized", "Description", null,
                CourseStatus.DRAFT);
        when(courseRepository.findByTrainerId(21L)).thenReturn(List.of(course));

        List<CourseDTO> result = courseService.getCoursesByTrainer(21L, 21L, false);

        assertEquals(1, result.size());
        assertNull(result.get(0).getCategory());
        assertNull(result.get(0).getCategoryName());
    }

    @Test
    void getCoursesByTrainerReturnsEmptyListWhenTrainerHasNoCourses() {
        when(courseRepository.findByTrainerId(55L)).thenReturn(List.of());

        assertTrue(courseService.getCoursesByTrainer(55L, 55L, false).isEmpty());
    }

    @Test
    void updateCourseUpdatesFieldsAndReturnsDto() {
        Course existing = new Course(10L, 21L, "Old name", "Old description", category,
                CourseStatus.DRAFT);
        UpdateCourseRequest request = new UpdateCourseRequest();
        request.setCourseName("  New name  ");
        request.setDescription("New description");
        request.setStatus("AVAILABLE");
        request.setCategory(8L);
        Category newCategory = new Category("Spring", "Spring framework");
        newCategory.setId(8L);
        when(courseRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(courseRepository.existsByTrainerIdAndCourseNameIgnoreCaseAndCourseIdNot(
                21L, "New name", 10L)).thenReturn(false);
        when(categoryRepository.findById(8L)).thenReturn(Optional.of(newCategory));
        when(courseRepository.save(existing)).thenReturn(existing);

        CourseDTO result = courseService.updateCourse(10L, request, 21L, false);

        assertEquals("New name", result.getCourseName());
        assertEquals("New description", result.getDescription());
        assertEquals(CourseStatus.AVAILABLE, result.getStatus());
        assertEquals(8L, result.getCategory());
        assertEquals("Spring", result.getCategoryName());
    }

    @Test
    void updateCourseAllowsKeepingItsOwnName() {
        Course existing = new Course(10L, 21L, "Java", "Old", category, CourseStatus.DRAFT);
        UpdateCourseRequest request = new UpdateCourseRequest();
        request.setCourseName("Java");
        request.setDescription("Updated");
        request.setStatus("DRAFT");
        request.setCategory(7L);
        when(courseRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(courseRepository.existsByTrainerIdAndCourseNameIgnoreCaseAndCourseIdNot(
                21L, "Java", 10L)).thenReturn(false);
        when(categoryRepository.findById(7L)).thenReturn(Optional.of(category));
        when(courseRepository.save(existing)).thenReturn(existing);

        CourseDTO result = courseService.updateCourse(10L, request, 21L, false);

        assertEquals("Java", result.getCourseName());
        verify(courseRepository).save(existing);
    }

    @Test
    void updateCourseRejectsDuplicateName() {
        Course existing = new Course(10L, 21L, "Java", "Old", category, CourseStatus.DRAFT);
        UpdateCourseRequest request = new UpdateCourseRequest();
        request.setCourseName("Spring");
        when(courseRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(courseRepository.existsByTrainerIdAndCourseNameIgnoreCaseAndCourseIdNot(
                21L, "Spring", 10L)).thenReturn(true);

        assertThrows(CourseExistsException.class,
                () -> courseService.updateCourse(10L, request, 21L, false));
        verify(courseRepository, never()).save(any());
    }

    @Test
    void updateCourseThrowsWhenCourseDoesNotExist() {
        UpdateCourseRequest request = new UpdateCourseRequest();
        when(courseRepository.findById(404L)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> courseService.updateCourse(404L, request, 21L, false));

        assertEquals("Course not found with ID: 404", exception.getMessage());
    }

    @Test
    void updateCourseThrowsWhenCategoryDoesNotExist() {
        Course existing = new Course(10L, 21L, "Java", "Old", category, CourseStatus.DRAFT);
        UpdateCourseRequest request = new UpdateCourseRequest();
        request.setCourseName("Java 2");
        request.setDescription("New");
        request.setStatus("AVAILABLE");
        request.setCategory(99L);
        when(courseRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(courseRepository.existsByTrainerIdAndCourseNameIgnoreCaseAndCourseIdNot(
                21L, "Java 2", 10L)).thenReturn(false);
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> courseService.updateCourse(10L, request, 21L, false));

        assertEquals("Category not found: 99", exception.getMessage());
    }

    @Test
    void updateCourseRejectsInvalidStatus() {
        Course existing = new Course(10L, 21L, "Java", "Old", category, CourseStatus.DRAFT);
        UpdateCourseRequest request = new UpdateCourseRequest();
        request.setCourseName("Java 2");
        request.setStatus("NOT_A_STATUS");
        when(courseRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(courseRepository.existsByTrainerIdAndCourseNameIgnoreCaseAndCourseIdNot(
                21L, "Java 2", 10L)).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> courseService.updateCourse(10L, request, 21L, false));
    }

    @Test
    void trainerCannotListAnotherTrainersCourses() {
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> courseService.getCoursesByTrainer(22L, 21L, false));
        verifyNoInteractions(courseRepository);
    }

    @Test
    void trainerCannotUpdateAnotherTrainersCourse() {
        Course existing = new Course(10L, 22L, "Old name", "Old description", category,
                CourseStatus.DRAFT);
        when(courseRepository.findById(10L)).thenReturn(Optional.of(existing));

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> courseService.updateCourse(10L, new UpdateCourseRequest(), 21L, false));
        verify(courseRepository, never()).save(any());
    }

    @Test
    void adminCanAssignCourseToRequestedTrainer() {
        CreateCourseRequest request = new CreateCourseRequest(
                "Admin-created", "Description", CourseStatus.DRAFT, 7L, 22L);
        when(categoryRepository.findById(7L)).thenReturn(Optional.of(category));
        when(userRoleService.getRoleForUser(22L)).thenReturn(RoleName.TRAINER);
        when(courseRepository.existsByTrainerIdAndCourseNameIgnoreCase(22L, "Admin-created"))
                .thenReturn(false);
        when(courseRepository.save(any(Course.class))).thenAnswer(invocation -> {
            Course saved = invocation.getArgument(0);
            return new Course(101L, saved.getTrainerId(), saved.getCourseName(),
                    saved.getDescription(), saved.getCategory(), saved.getStatus());
        });

        CourseDTO result = courseService.addCourse(request, 1L, true);

        assertEquals(22L, result.getTrainerId());
    }

    @Test
    void adminCannotAssignCourseToNonTrainer() {
        CreateCourseRequest request = new CreateCourseRequest(
                "Admin-created", "Description", CourseStatus.DRAFT, 7L, 22L);
        when(userRoleService.getRoleForUser(22L)).thenReturn(RoleName.LEARNER);

        assertThrows(IllegalArgumentException.class,
                () -> courseService.addCourse(request, 1L, true));
        verifyNoInteractions(categoryRepository, courseRepository);
    }
}
