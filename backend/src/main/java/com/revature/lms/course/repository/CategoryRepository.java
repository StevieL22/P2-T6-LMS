package com.revature.lms.course.repository;

import jakarta.persistence.Column;
import org.springframework.data.jpa.repository.JpaRepository;
import com.revature.lms.course.domain.Category;

import java.util.List;
//used to retrieve/save data in db


public interface CategoryRepository extends JpaRepository<Category, Long>{



    List<Category> findByName(String name);




}
