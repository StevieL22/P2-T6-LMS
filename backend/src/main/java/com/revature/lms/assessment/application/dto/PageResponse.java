package com.revature.lms.assessment.application.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * One page of results in a stable JSON shape (Spring's own Page object is not meant to be sent as JSON).
 * page is 0-based.
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
