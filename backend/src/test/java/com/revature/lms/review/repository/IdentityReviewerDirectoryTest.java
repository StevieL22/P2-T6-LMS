package com.revature.lms.review.repository;

import com.revature.lms.identity.domain.entity.User;
import com.revature.lms.identity.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Reviewer names come from M1's users: "First L." - never the e-mail address. */
class IdentityReviewerDirectoryTest {

    private final UserRepository users = mock(UserRepository.class);
    private final IdentityReviewerDirectory directory = new IdentityReviewerDirectory(users);

    private static User user(long id, String first, String last) {
        User user = mock(User.class);
        when(user.getUserId()).thenReturn(id);
        when(user.getFirstName()).thenReturn(first);
        when(user.getLastName()).thenReturn(last);
        return user;
    }

    @Test
    void showsFirstNameAndLastInitial() {
        List<User> found = List.of(user(7L, "Leo", "Learner"), user(8L, "Ana", ""), user(9L, " ", null));
        when(users.findAllById(List.of(7L, 8L, 9L, 10L))).thenReturn(found);

        Map<Long, String> names = directory.displayNames(List.of(7L, 8L, 9L, 10L));

        assertThat(names).containsOnly(
                Map.entry(7L, "Leo L."), Map.entry(8L, "Ana"), Map.entry(9L, "Learner"), Map.entry(10L, "Learner"));
    }

    @Test
    void noIdsMeansNoQuery() {
        assertThat(directory.displayNames(List.of())).isEmpty();
        verifyNoInteractions(users);
    }
}
