package com.revature.lms.course.controller;

import com.revature.lms.course.domain.Course;
import com.revature.lms.course.dto.CourseDTO;
import com.revature.lms.course.dto.CreateCourseRequest;
import com.revature.lms.course.dto.UpdateCourseRequest;
import com.revature.lms.course.service.CourseService;
import com.revature.lms.identity.security.LmsUserPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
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
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAINER')")
    public ResponseEntity<CourseDTO> saveCourse(
            @RequestBody CreateCourseRequest request,
            Authentication authentication) {
        LmsUserPrincipal actor = actor(authentication);
        return ResponseEntity.ok(service.addCourse(request, actor.userId(), isAdmin(authentication)));
    }

    @GetMapping
    public ResponseEntity<List<CourseDTO>> getAllCourses() {
        return ResponseEntity.ok(
                service.getAllCourses()
        );
    }

    @GetMapping("/trainer/{trainerId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAINER')")
    public ResponseEntity<List<CourseDTO>> getCoursesByTrainer(
            @PathVariable Long trainerId,
            Authentication authentication) {
        LmsUserPrincipal actor = actor(authentication);
        return ResponseEntity.ok(
                service.getCoursesByTrainer(trainerId, actor.userId(), isAdmin(authentication))
        );
    }

    @GetMapping("/{id}")
    public CourseDTO getCourse(@PathVariable Long id){
        return service.getCourse(id);
    }
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAINER')")
    public ResponseEntity<CourseDTO> updateCourse(
            @PathVariable Long id,
            @RequestBody UpdateCourseRequest request,
            Authentication authentication) {
        LmsUserPrincipal actor = actor(authentication);
        return ResponseEntity.ok(
                service.updateCourse(id, request, actor.userId(), isAdmin(authentication))
        );
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteCourse(@PathVariable Long id) {
        service.deleteCourse(id);
        return ResponseEntity.noContent().build();
    }

    private LmsUserPrincipal actor(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof LmsUserPrincipal principal)) {
            throw new AccessDeniedException("An LMS user identity is required.");
        }
        return principal;
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }
}
