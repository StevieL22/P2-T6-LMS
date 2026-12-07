package com.revature.lms.common.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

public record M4PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public static <S, T> M4PageResponse<T> from(Page<S> page, Function<S, T> mapper) {
        return new M4PageResponse<>(page.getContent().stream().map(mapper).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
