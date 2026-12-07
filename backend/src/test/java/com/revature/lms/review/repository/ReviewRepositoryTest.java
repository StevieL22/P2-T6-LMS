package com.revature.lms.review.repository;

import com.revature.lms.review.ReviewH2;
import com.revature.lms.review.domain.entity.Review;
import com.revature.lms.review.domain.enums.ReviewStatus;
import com.revature.lms.review.repository.ReviewRepository.RatingCount;
import com.revature.lms.review.repository.ReviewRepository.StatusCount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DataJpaTest(properties = {
        ReviewH2.DRIVER, ReviewH2.USER, ReviewH2.PASSWORD, ReviewH2.DDL, ReviewH2.SCHEMA,
        ReviewH2.FLYWAY_OFF, ReviewH2.SQL_INIT_OFF,
        "spring.datasource.url=jdbc:h2:mem:review-repo;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS monolith"
})
class ReviewRepositoryTest {

    @Autowired
    private ReviewRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private Review review(long enrollmentId, long courseId, long userId, long rating, ReviewStatus status, boolean active) {
        return Review.builder()
                .enrollmentId(enrollmentId)
                .courseId(courseId)
                .userId(userId)
                .rating(rating)
                .comment("Comment for enrolment " + enrollmentId)
                .status(status)
                .active(active)
                .build();
    }

    @Test
    void saveGeneratesIdTimestampsAndDefaults() {
        Review saved = repository.saveAndFlush(Review.builder()
                .enrollmentId(11L).courseId(1L).userId(7L).rating(4L).comment("Great course").build());

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getStatus()).isEqualTo(ReviewStatus.PENDING);
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.getRejectionReason()).isNull();
    }

    @Test
    void rejectionReasonAndModerationFieldsArePersisted() {
        Review r = review(11, 1, 7, 2, ReviewStatus.REJECTED, true);
        r.setRejectionReason("Contains personal information");
        r.setModeratedBy(1L);
        r.setModeratedAt(OffsetDateTime.parse("2026-12-01T10:00:00Z"));
        Long id = repository.saveAndFlush(r).getId();

        Review found = repository.findById(id).orElseThrow();
        assertThat(found.getRejectionReason()).isEqualTo("Contains personal information");
        assertThat(found.getModeratedBy()).isEqualTo(1L);
        assertThat(found.getModeratedAt()).isNotNull();
    }

    @Test
    void onlyOneReviewRowPerEnrolment() {
        repository.saveAndFlush(review(11, 1, 7, 5, ReviewStatus.PENDING, true));

        assertThatThrownBy(() -> repository.saveAndFlush(review(11, 1, 7, 3, ReviewStatus.PENDING, true)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findByIdAndActiveTrueHidesSoftDeletedReviews() {
        Long activeId = repository.save(review(11, 1, 7, 5, ReviewStatus.APPROVED, true)).getId();
        Long deletedId = repository.save(review(21, 1, 8, 5, ReviewStatus.APPROVED, false)).getId();

        assertThat(repository.findByIdAndActiveTrue(activeId)).isPresent();
        assertThat(repository.findByIdAndActiveTrue(deletedId)).isEmpty();
    }

    @Test
    void findByEnrollmentIdAlsoFindsSoftDeletedRows() {
        repository.save(review(11, 1, 7, 5, ReviewStatus.APPROVED, false));

        assertThat(repository.findByEnrollmentId(11L)).isPresent();
        assertThat(repository.findByEnrollmentId(99L)).isEmpty();
    }

    @Test
    void myReviewsAreActiveOnesOfThatLearnerNewestFirst() {
        OffsetDateTime base = OffsetDateTime.parse("2026-11-01T10:00:00Z");
        Review older = review(11, 1, 7, 5, ReviewStatus.APPROVED, true);
        older.setCreatedAt(base);
        Review newer = review(13, 3, 7, 3, ReviewStatus.PENDING, true);
        newer.setCreatedAt(base.plusDays(2));
        repository.saveAndFlush(older);
        repository.saveAndFlush(newer);
        repository.saveAndFlush(review(12, 2, 7, 1, ReviewStatus.PENDING, false));
        repository.saveAndFlush(review(21, 1, 8, 4, ReviewStatus.PENDING, true));

        List<Review> mine = repository.findByUserIdAndActiveTrueOrderByCreatedAtDesc(7L);

        assertThat(mine).extracting(Review::getEnrollmentId).containsExactly(13L, 11L);
    }

    @Test
    void courseListContainsOnlyApprovedActiveReviewsOfThatCourseInTheRequestedOrder() {
        repository.save(review(11, 1, 7, 3, ReviewStatus.APPROVED, true));
        repository.save(review(21, 1, 8, 5, ReviewStatus.APPROVED, true));
        repository.save(review(31, 1, 9, 1, ReviewStatus.APPROVED, false));
        repository.save(review(41, 1, 10, 2, ReviewStatus.PENDING, true));
        repository.save(review(51, 1, 11, 4, ReviewStatus.REJECTED, true));
        repository.save(review(13, 3, 7, 5, ReviewStatus.APPROVED, true));

        Page<Review> highest = repository.findByCourseIdAndStatusAndActiveTrue(
                1L, ReviewStatus.APPROVED, PageRequest.of(0, 10, Sort.by(Sort.Order.desc("rating"))));
        Page<Review> lowest = repository.findByCourseIdAndStatusAndActiveTrue(
                1L, ReviewStatus.APPROVED, PageRequest.of(0, 1, Sort.by(Sort.Order.asc("rating"))));

        assertThat(highest.getContent()).extracting(Review::getRating).containsExactly(5L, 3L);
        assertThat(lowest.getTotalElements()).isEqualTo(2);
        assertThat(lowest.getTotalPages()).isEqualTo(2);
        assertThat(lowest.getContent()).extracting(Review::getRating).containsExactly(3L);
    }

    @Test
    void moderationQueueCanBeFilteredByStatusOrShowAllActive() {
        repository.save(review(11, 1, 7, 3, ReviewStatus.PENDING, true));
        repository.save(review(21, 1, 8, 5, ReviewStatus.APPROVED, true));
        repository.save(review(31, 1, 9, 1, ReviewStatus.PENDING, false));
        repository.save(review(13, 3, 7, 2, ReviewStatus.REJECTED, true));

        Page<Review> pending = repository.findByStatusAndActiveTrue(ReviewStatus.PENDING, PageRequest.of(0, 10));
        Page<Review> all = repository.findByActiveTrue(PageRequest.of(0, 10));

        assertThat(pending.getContent()).extracting(Review::getEnrollmentId).containsExactly(11L);
        assertThat(all.getTotalElements()).isEqualTo(3);
    }

    @Test
    void countsActiveReviewsPerStatus() {
        repository.save(review(11, 1, 7, 3, ReviewStatus.PENDING, true));
        repository.save(review(21, 1, 8, 5, ReviewStatus.PENDING, true));
        repository.save(review(31, 1, 9, 1, ReviewStatus.APPROVED, true));
        repository.save(review(41, 1, 10, 1, ReviewStatus.APPROVED, false));

        Map<ReviewStatus, Long> counts = repository.countActiveByStatus().stream()
                .collect(Collectors.toMap(StatusCount::getStatus, StatusCount::getTotal));

        assertThat(counts).containsEntry(ReviewStatus.PENDING, 2L)
                .containsEntry(ReviewStatus.APPROVED, 1L)
                .doesNotContainKey(ReviewStatus.REJECTED);
    }

    @Test
    void ratingCountsGroupApprovedActiveReviewsByCourseAndStars() {
        repository.save(review(11, 1, 7, 5, ReviewStatus.APPROVED, true));
        repository.save(review(21, 1, 8, 5, ReviewStatus.APPROVED, true));
        repository.save(review(31, 1, 9, 4, ReviewStatus.APPROVED, true));
        repository.save(review(41, 1, 10, 1, ReviewStatus.PENDING, true));
        repository.save(review(51, 1, 11, 1, ReviewStatus.APPROVED, false));
        repository.save(review(13, 3, 7, 2, ReviewStatus.APPROVED, true));
        repository.save(review(61, 2, 12, 3, ReviewStatus.APPROVED, true));

        List<RatingCount> rows = repository.countApprovedRatings(List.of(1L, 3L));

        Map<String, Long> byKey = rows.stream().collect(Collectors.toMap(
                r -> r.getCourseId() + ":" + r.getRating(), RatingCount::getTotal));
        assertThat(byKey).containsOnly(
                Map.entry("1:5", 2L), Map.entry("1:4", 1L), Map.entry("3:2", 1L));
    }
}
