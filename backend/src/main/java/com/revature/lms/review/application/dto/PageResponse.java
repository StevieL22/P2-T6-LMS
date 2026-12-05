package com.revature.lms.review.application.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/** A stable page shape for the API (Spring's Page JSON is not a stable contract). page is 0-based. */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
