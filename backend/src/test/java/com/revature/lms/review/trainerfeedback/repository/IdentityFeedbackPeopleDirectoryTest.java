package com.revature.lms.review.trainerfeedback.repository;

import com.revature.lms.identity.domain.entity.User;
import com.revature.lms.identity.repository.UserRepository;
import com.revature.lms.review.trainerfeedback.application.service.FeedbackPeopleDirectory.Person;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Full names + e-mail from M1's users - used ONLY in admin views (trainer names, and learner names for abuse cases). */
class IdentityFeedbackPeopleDirectoryTest {

    private final UserRepository users = mock(UserRepository.class);
    private final IdentityFeedbackPeopleDirectory directory = new IdentityFeedbackPeopleDirectory(users);

    private static User user(long id, String first, String last, String email) {
        User user = mock(User.class);
        when(user.getUserId()).thenReturn(id);
        when(user.getFirstName()).thenReturn(first);
        when(user.getLastName()).thenReturn(last);
        when(user.getEmail()).thenReturn(email);
        return user;
    }

    @Test
    void returnsFullNameAndEmailAndSkipsUnknownUsers() {
        List<User> found = List.of(
                user(5L, "Tara", "Trainer", "tara@lms.test"),
                user(7L, "Leo", null, "leo@lms.test"),
                user(8L, " ", " ", "nameless@lms.test"));
        when(users.findAllById(List.of(5L, 7L, 8L, 99L))).thenReturn(found);

        Map<Long, Person> people = directory.find(List.of(5L, 7L, 8L, 99L));

        assertThat(people).containsOnlyKeys(5L, 7L, 8L);
        assertThat(people.get(5L)).isEqualTo(new Person(5L, "Tara Trainer", "tara@lms.test"));
        assertThat(people.get(7L).fullName()).isEqualTo("Leo");
        assertThat(people.get(8L).fullName()).isEqualTo("nameless@lms.test");
    }

    @Test
    void noIdsMeansNoQuery() {
        assertThat(directory.find(List.of())).isEmpty();
        assertThat(directory.find(null)).isEmpty();
        verifyNoInteractions(users);
    }
}
