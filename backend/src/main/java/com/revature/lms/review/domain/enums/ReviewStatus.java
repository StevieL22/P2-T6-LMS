package com.revature.lms.review.domain.enums;

/** Moderation state of a review. New and edited reviews start as PENDING until an admin decides. */
public enum ReviewStatus {
    PENDING,
    APPROVED,
    REJECTED
}
