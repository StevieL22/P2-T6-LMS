package com.revature.lms.enrolment.repository;

import com.revature.lms.enrolment.domain.Enrolment;
import com.revature.lms.enrolment.domain.EnrolmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnrolmentRepository extends JpaRepository<Enrolment, Long> {

    Optional<Enrolment> findByUserIdAndCourseId(Long userId, Long courseId);

    Optional<Enrolment> findByIdAndUserId(Long id, Long userId);

    Page<Enrolment> findByUserIdOrderByEnrolledAtDescIdDesc(Long userId, Pageable pageable);

    Page<Enrolment> findByCourseIdOrderByEnrolledAtDescIdDesc(Long courseId, Pageable pageable);

    List<Enrolment> findByCourseIdAndStatus(Long courseId, EnrolmentStatus status);
}
