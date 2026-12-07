package com.revature.lms.review.repository;

import com.revature.lms.review.application.service.CourseGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Read-only SQL lookup of monolith.course (M2's table) until M2's course service is on develop.
 * Named with a "Review" prefix so its bean name can never clash with an M2 class.
 * V1 allows is_active to be NULL; NULL counts as active.
 */
@Component
public class JdbcReviewCourseGateway implements CourseGateway {

    private static final String COLUMNS =
            "SELECT course_id, trainer_id, name, COALESCE(is_active, TRUE) AS active FROM monolith.course ";

    private static final RowMapper<CourseInfo> MAPPER = (rs, row) -> new CourseInfo(
            rs.getLong("course_id"), rs.getLong("trainer_id"), rs.getString("name"), rs.getBoolean("active"));

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbc;

    public JdbcReviewCourseGateway(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.namedJdbc = new NamedParameterJdbcTemplate(jdbcTemplate);
    }

    @Override
    public Optional<CourseInfo> findById(Long courseId) {
        return jdbcTemplate.query(COLUMNS + "WHERE course_id = ?", MAPPER, courseId).stream().findFirst();
    }

    @Override
    public List<CourseInfo> findActiveByTrainer(Long trainerId) {
        return jdbcTemplate.query(
                COLUMNS + "WHERE trainer_id = ? AND COALESCE(is_active, TRUE) = TRUE ORDER BY name, course_id",
                MAPPER, trainerId);
    }

    @Override
    public List<CourseInfo> findAllActive() {
        return jdbcTemplate.query(COLUMNS + "WHERE COALESCE(is_active, TRUE) = TRUE ORDER BY name, course_id", MAPPER);
    }

    @Override
    public Map<Long, String> findNames(Collection<Long> courseIds) {
        Map<Long, String> names = new HashMap<>();
        if (courseIds == null || courseIds.isEmpty()) {
            return names;
        }
        namedJdbc.query("SELECT course_id, name FROM monolith.course WHERE course_id IN (:ids)",
                Map.of("ids", courseIds),
                rs -> {
                    names.put(rs.getLong("course_id"), rs.getString("name"));
                });
        return names;
    }
}
