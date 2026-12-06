package com.revature.lms.review.presentation;

import com.revature.lms.identity.domain.entity.AppRole;
import com.revature.lms.identity.domain.entity.User;
import com.revature.lms.identity.domain.entity.UserRole;
import com.revature.lms.identity.domain.enums.RoleName;
import com.revature.lms.identity.repository.AppRoleRepository;
import com.revature.lms.identity.repository.UserRepository;
import com.revature.lms.identity.repository.UserRoleRepository;
import com.revature.lms.identity.security.JwtService;
import com.revature.lms.review.ReviewH2;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.EnumMap;
import java.util.Map;

/**
 * Full Spring context on H2 with M1's real security: users are saved through M1's repositories and
 * tokens are signed by M1's JwtService, so every request goes through the real JWT decoder and
 * LmsJwtAuthenticationConverter (which reads the user's role from the database).
 */
@SpringBootTest(properties = {
        ReviewH2.DRIVER, ReviewH2.USER, ReviewH2.PASSWORD, ReviewH2.DDL, ReviewH2.SCHEMA,
        ReviewH2.FLYWAY_OFF, ReviewH2.SQL_INIT_OFF,
        ReviewH2.JWT_SECRET, ReviewH2.JWT_ISSUER, ReviewH2.JWT_EXPIRATION, ReviewH2.CORS,
        ReviewH2.LOGIN_ATTEMPTS, ReviewH2.LOCKOUT,
        "spring.datasource.url=jdbc:h2:mem:review-web;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS monolith"
})
@AutoConfigureMockMvc
@ActiveProfiles("test") // the default profile is dev, whose DataSourceConfig needs MySQL
public abstract class ReviewWebTestSupport {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;
    @Autowired
    private UserRepository users;
    @Autowired
    private AppRoleRepository roles;
    @Autowired
    private UserRoleRepository userRoles;

    /** user ids created for this test, by role (one user per role) */
    protected final Map<RoleName, Long> ids = new EnumMap<>(RoleName.class);
    protected Long otherLearnerId;

    @BeforeEach
    void seedUsers() {
        userRoles.deleteAll();
        users.deleteAll();
        roles.deleteAll();
        for (RoleName role : RoleName.values()) {
            roles.save(new AppRole(role));
        }
        ids.put(RoleName.ADMIN, create("admin@lms.test", "Ada", "Admin", RoleName.ADMIN));
        ids.put(RoleName.TRAINER, create("trainer@lms.test", "Tara", "Trainer", RoleName.TRAINER));
        ids.put(RoleName.LEARNER, create("learner@lms.test", "Leo", "Learner", RoleName.LEARNER));
        otherLearnerId = create("other@lms.test", "Olga", "Other", RoleName.LEARNER);
    }

    /** Extra users for a scenario (for example more learners than the default two). */
    protected Long createUser(String email, String first, String last, RoleName role) {
        return create(email, first, last, role);
    }

    private Long create(String email, String first, String last, RoleName role) {
        User user = users.save(new User(email, "not-used", first, last, null));
        userRoles.save(new UserRole(user, roles.findByName(role).orElseThrow()));
        return user.getUserId();
    }

    /** "Bearer <real signed JWT>" for the seeded user with this role. */
    protected String bearer(RoleName role) {
        return "Bearer " + jwtService.generateToken(ids.get(role), role.name().toLowerCase() + "@lms.test", role);
    }

    protected String bearerFor(Long userId, RoleName role) {
        return "Bearer " + jwtService.generateToken(userId, "user" + userId + "@lms.test", role);
    }
}
