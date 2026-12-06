package com.revature.lms.review.trainerfeedback.application.service;

import java.util.Collection;
import java.util.Map;

/**
 * Full name and e-mail of users (M1's users, read-only). Used ONLY by the admin views of trainer feedback:
 * trainer names in insights, and learner names in a trainer's detail (for abuse cases).
 * Trainer and learner views never call it, so they cannot leak who wrote an answer.
 */
public interface FeedbackPeopleDirectory {

    /** Users found, by id; unknown ids are missing from the map. */
    Map<Long, Person> find(Collection<Long> userIds);

    record Person(Long userId, String fullName, String email) {
    }
}
