package com.revature.lms.content.dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Lists sibling IDs in the desired order. The service checks for duplicates and membership. */
public record ReorderRequest(@NotEmpty List<@NotNull @Positive Long> orderedIds) {
}
