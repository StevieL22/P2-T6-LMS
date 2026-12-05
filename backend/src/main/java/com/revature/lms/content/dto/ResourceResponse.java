package com.revature.lms.content.dto;

import com.revature.lms.content.domain.ResourceType;

/** Metadata needed to display a supplementary resource. */
public record ResourceResponse(
        Long id,
        Long lessonId,
        String title,
        ResourceType resourceType,
        String resourceUrl,
        Long position
) {
}
