package com.revature.lms.course.controller;
import com.revature.lms.course.domain.Course;
import com.revature.lms.course.dto.CourseDTO;
import com.revature.lms.course.dto.CreateCourseRequest;
import com.revature.lms.course.dto.UpdateCourseRequest;
import com.revature.lms.course.service.CourseService;
import org.apache.coyote.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("api/courses")
@CrossOrigin(origins = "http://localhost:3000")
public class CourseController {


    private final CourseService service;

    public CourseController(CourseService service) {

        this.service = service;
    }

    @PostMapping
    public ResponseEntity<CourseDTO> saveCourse(@RequestBody CreateCourseRequest request){
        return ResponseEntity.ok(service.addCourse(request));
    }

    @GetMapping
        public ResponseEntity<List<CourseDTO>> getAllCourses(){
        return ResponseEntity.ok(
                service.getAllCourses()
        );
    }

    @GetMapping("/trainer/{trainerId}")
    public ResponseEntity<List<CourseDTO>> getCoursesByTrainer(
            @PathVariable Long trainerId) {
        return ResponseEntity.ok(
                service.getCoursesByTrainer(trainerId)
        );
    }

    @GetMapping("/{id}")
    public Course getCourse(@PathVariable Long id){
        return service.getCourse(id);
    }
    @PutMapping("/{id}")
    public ResponseEntity<CourseDTO> updateCourse(
            @PathVariable Long id,
            @RequestBody UpdateCourseRequest request){
        return ResponseEntity.ok(service.updateCourse(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCourse(@PathVariable Long id){
        service.deleteCourse(id);
        return ResponseEntity.noContent().build();
    }

}
