package com.lms.domain;

import com.revature.lms.course.domain.Category;
import com.revature.lms.course.domain.Course;
import com.revature.lms.course.domain.CourseStatus;
import com.revature.lms.course.dto.CourseDTO;
import com.revature.lms.course.dto.CreateCourseRequest;
import com.revature.lms.course.dto.UpdateCourseRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DomainAndDtoTest {

    @Test
    void categoryConstructorsAndAccessorsWork() {
        Category category = new Category("Java", "Java courses");
        category.setId(3L);
        assertEquals(3L, category.getId());
        assertEquals("Java", category.getName());
        assertEquals("Java courses", category.getDescription());

        category.setName("Spring");
        category.setDescription("Spring courses");
        assertEquals("Spring", category.getName());
        assertEquals("Spring courses", category.getDescription());
    }

    @Test
    void courseConstructorsAndAccessorsWork() {
        Category category = new Category("Java", "Java courses");
        Course course = new Course(4L, 21L, "Java Basics", "Description", category,
                CourseStatus.DRAFT);
        assertEquals(4L, course.getCourseId());
        assertEquals(21L, course.getTrainerId());
        assertEquals("Java Basics", course.getCourseName());
        assertEquals("Description", course.getDescription());
        assertSame(category, course.getCategory());
        assertEquals(CourseStatus.DRAFT, course.getStatus());

        course.setTrainerId(22L);
        course.setCourseName("Advanced Java");
        course.setDescription("Updated");
        course.setCategory(null);
        course.setStatus(CourseStatus.ARCHIVED);
        assertEquals(22L, course.getTrainerId());
        assertEquals("Advanced Java", course.getCourseName());
        assertEquals("Updated", course.getDescription());
        assertNull(course.getCategory());
        assertEquals(CourseStatus.ARCHIVED, course.getStatus());
    }

    @Test
    void courseDtoNoArgConstructorAndAccessorsWork() {
        CourseDTO dto = new CourseDTO();
        dto.setCourseId(1L);
        dto.setCourseName("Java");
        dto.setDescription("Basics");
        dto.setStatus(CourseStatus.AVAILABLE);
        dto.setTrainerId(21L);
        dto.setCategory(7L);
        dto.setCategoryName("Programming");

        assertEquals(1L, dto.getCourseId());
        assertEquals("Java", dto.getCourseName());
        assertEquals("Basics", dto.getDescription());
        assertEquals(CourseStatus.AVAILABLE, dto.getStatus());
        assertEquals(21L, dto.getTrainerId());
        assertEquals(7L, dto.getCategory());
        assertEquals("Programming", dto.getCategoryName());

        CourseDTO constructed = new CourseDTO(2L, "SQL", "DB", CourseStatus.DRAFT,
                22L, 8L, "Database");
        assertEquals(2L, constructed.getCourseId());
        assertEquals(8L, constructed.getCategory());
        assertEquals("Database", constructed.getCategoryName());
    }

    @Test
    void createCourseRequestConstructorsAndAccessorsWork() {
        CreateCourseRequest request = new CreateCourseRequest();
        request.setCourseName("Java");
        request.setDescription("Basics");
        request.setStatus(CourseStatus.AVAILABLE);
        request.setCategory(7L);
        request.setTrainerId(21L);

        assertEquals("Java", request.getCourseName());
        assertEquals("Basics", request.getDescription());
        assertEquals(CourseStatus.AVAILABLE, request.getStatus());
        assertEquals(7L, request.getCategory());
        assertEquals(21L, request.getTrainerId());

        CreateCourseRequest constructed = new CreateCourseRequest("SQL", "DB",
                CourseStatus.DRAFT, 8L, 22L);
        assertEquals("SQL", constructed.getCourseName());
        assertEquals(8L, constructed.getCategory());
    }

    @Test
    void updateCourseRequestAccessorsWork() {
        UpdateCourseRequest request = new UpdateCourseRequest();
        request.setCourseName("Spring");
        request.setDescription("Framework");
        request.setStatus("AVAILABLE");
        request.setCategory(9L);

        assertEquals("Spring", request.getCourseName());
        assertEquals("Framework", request.getDescription());
        assertEquals("AVAILABLE", request.getStatus());
        assertEquals(9L, request.getCategory());
    }

    @Test
    void courseStatusContainsExpectedValues() {
        assertArrayEquals(new CourseStatus[]{CourseStatus.DRAFT, CourseStatus.AVAILABLE,
                        CourseStatus.ARCHIVED, CourseStatus.UNAVAILABLE},
                CourseStatus.values());
        assertEquals(CourseStatus.AVAILABLE, CourseStatus.valueOf("AVAILABLE"));
    }
}
