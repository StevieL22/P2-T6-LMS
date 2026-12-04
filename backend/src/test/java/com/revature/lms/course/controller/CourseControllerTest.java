package com.revature.lms.course.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.revature.lms.common.exception.CourseExistsException;
import com.revature.lms.identity.presentation.GlobalExceptionHandler;
import com.revature.lms.course.domain.Category;
import com.revature.lms.course.domain.Course;
import com.revature.lms.course.domain.CourseStatus;
import com.revature.lms.course.dto.CourseDTO;
import com.revature.lms.course.dto.CreateCourseRequest;
import com.revature.lms.course.dto.UpdateCourseRequest;
import com.revature.lms.course.service.CourseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class CourseControllerTest {

    @Mock private CourseService courseService;
    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        mockMvc = MockMvcBuilders.standaloneSetup(new CourseController(courseService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getAllCoursesReturnsCourseList() throws Exception {
        CourseDTO dto = new CourseDTO(1L, "Java", "Basics", CourseStatus.AVAILABLE,
                21L, 7L, "Programming");
        when(courseService.getAllCourses()).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].courseId").value(1))
                .andExpect(jsonPath("$[0].courseName").value("Java"));
    }

    @Test
    void getCoursesByTrainerReturnsTrainerCourses() throws Exception {
        when(courseService.getCoursesByTrainer(21L)).thenReturn(List.of());

        mockMvc.perform(get("/api/courses/trainer/21"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(courseService).getCoursesByTrainer(21L);
    }

    @Test
    void getCourseReturnsEntity() throws Exception {
        Category category = new Category("Programming", "Programming topics");
        category.setId(7L);
        Course course = new Course(4L, 21L, "Java", "Basics", category,
                CourseStatus.AVAILABLE);
        when(courseService.getCourse(4L)).thenReturn(course);

        mockMvc.perform(get("/api/courses/4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(4))
                .andExpect(jsonPath("$.courseName").value("Java"));
    }

    @Test
    void createCourseReturnsCreatedDto() throws Exception {
        CreateCourseRequest request = new CreateCourseRequest(
                "Java", "Basics", CourseStatus.AVAILABLE, 7L, 21L);
        CourseDTO response = new CourseDTO(9L, "Java", "Basics", CourseStatus.AVAILABLE,
                21L, 7L, "Programming");
        when(courseService.addCourse(any(CreateCourseRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseId").value(9))
                .andExpect(jsonPath("$.courseName").value("Java"));
    }

    @Test
    void createCourseReturnsConflictForDuplicate() throws Exception {
        when(courseService.addCourse(any(CreateCourseRequest.class)))
                .thenThrow(new CourseExistsException("You already have a course with this name."));
        CreateCourseRequest request = new CreateCourseRequest(
                "Java", "Basics", CourseStatus.AVAILABLE, 7L, 21L);

        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You already have a course with this name."));
    }

    @Test
    void updateCourseReturnsUpdatedDto() throws Exception {
        UpdateCourseRequest request = new UpdateCourseRequest();
        request.setCourseName("Spring");
        request.setDescription("Spring basics");
        request.setStatus("AVAILABLE");
        request.setCategory(8L);
        CourseDTO response = new CourseDTO(4L, "Spring", "Spring basics",
                CourseStatus.AVAILABLE, 21L, 8L, "Frameworks");
        when(courseService.updateCourse(eq(4L), any(UpdateCourseRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/courses/4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseName").value("Spring"));
    }
}
