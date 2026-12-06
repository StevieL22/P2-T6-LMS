package com.revature.lms.review.repository;

import com.revature.lms.identity.domain.entity.User;
import com.revature.lms.identity.repository.UserRepository;
import com.revature.lms.review.application.service.ReviewerDirectory;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Reviewer names from M1's UserRepository (on develop, used read-only, never edited).
 * Shows "First L." - never the e-mail - and "Learner" when the user is missing or has no first name.
 */
@Component
public class IdentityReviewerDirectory implements ReviewerDirectory {

    static final String UNKNOWN = "Learner";

    private final UserRepository users;

    public IdentityReviewerDirectory(UserRepository users) {
        this.users = users;
    }

    @Override
    public Map<Long, String> displayNames(Collection<Long> userIds) {
        Map<Long, String> names = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return names;
        }
        for (User user : users.findAllById(userIds)) {
            names.put(user.getUserId(), displayName(user.getFirstName(), user.getLastName()));
        }
        for (Long id : userIds) {
            names.putIfAbsent(id, UNKNOWN);
        }
        return names;
    }

    private static String displayName(String first, String last) {
        String firstName = first == null ? "" : first.trim();
        if (firstName.isEmpty()) {
            return UNKNOWN;
        }
        String lastName = last == null ? "" : last.trim();
        return lastName.isEmpty() ? firstName : firstName + " " + lastName.charAt(0) + ".";
    }
}
