package com.revature.lms.review.trainerfeedback.repository;

import com.revature.lms.identity.domain.entity.User;
import com.revature.lms.identity.repository.UserRepository;
import com.revature.lms.review.trainerfeedback.application.service.FeedbackPeopleDirectory;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/** Full names from M1's UserRepository (on develop, used read-only). A user without a name shows the e-mail. */
@Component
public class IdentityFeedbackPeopleDirectory implements FeedbackPeopleDirectory {

    private final UserRepository users;

    public IdentityFeedbackPeopleDirectory(UserRepository users) {
        this.users = users;
    }

    @Override
    public Map<Long, Person> find(Collection<Long> userIds) {
        Map<Long, Person> people = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return people;
        }
        for (User user : users.findAllById(userIds)) {
            people.put(user.getUserId(), new Person(user.getUserId(), fullName(user), user.getEmail()));
        }
        return people;
    }

    private static String fullName(User user) {
        String name = (trim(user.getFirstName()) + " " + trim(user.getLastName())).trim();
        return name.isEmpty() ? user.getEmail() : name;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
