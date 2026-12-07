package com.revature.lms.course.service;

import com.revature.lms.course.dto.CategoryDTO;
import com.revature.lms.course.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categories;

    public CategoryService(CategoryRepository categories) {
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<CategoryDTO> getAllCategories() {
        return categories.findAll().stream()
                .map(category -> new CategoryDTO(
                        category.getId(),
                        category.getName(),
                        category.getDescription()))
                .toList();
    }
}
