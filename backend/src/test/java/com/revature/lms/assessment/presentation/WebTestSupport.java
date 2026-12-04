package com.revature.lms.assessment.presentation;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.revature.lms.assessment.domain.enums.UserRole;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.function.Consumer;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/**
 * Shared helpers for the web-layer tests.
 *
 * The JWT settings use the SAME property names and token format as the Identity module (M1, feature-m1):
 * HS256, Base64 secret in app.security.jwt.secret, issuer in app.security.jwt.issuer,
 * user id in "sub", role (ADMIN/TRAINER/LEARNER) in the "role" claim. So a token from M1's login works here.
 * The secret below is a TEST-ONLY value.
 */
public final class WebTestSupport {

    public static final String ISSUER = "https://lms.revature.com";
    public static final String SECRET_BASE64 = "YXNzZXNzbWVudC1tb2R1bGUtdGVzdC1vbmx5LXNlY3JldC1ub3QtZm9yLXByb2Q=";

    /** Use in @TestPropertySource(properties = ...). */
    public static final String SECRET_PROPERTY = "app.security.jwt.secret=" + SECRET_BASE64;
    public static final String ISSUER_PROPERTY = "app.security.jwt.issuer=" + ISSUER;

    private WebTestSupport() {
    }

    /**
     * Pretends the request carries a valid token for this user (Spring Security's test support).
     * Used by the controller tests, which are about the endpoints, not about checking signatures.
     */
    public static RequestPostProcessor asUser(long userId, UserRole role) {
        return jwt()
                .jwt(token -> token.subject(String.valueOf(userId)).claim("role", role.name()).issuer(ISSUER))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    /** A real signed token in M1's format, for the security tests. Customise the claims to make it invalid. */
    public static String mintToken(String base64Secret, Consumer<JwtClaimsSet.Builder> claims) {
        SecretKeySpec key = new SecretKeySpec(Base64.getDecoder().decode(base64Secret), "HmacSHA256");
        Instant now = Instant.now();
        JwtClaimsSet.Builder builder = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900))
                .subject("7")
                .claim("email", "learner@example.com")
                .claim("role", "LEARNER");
        claims.accept(builder);
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), builder.build()))
                .getTokenValue();
    }

    public static String validLearnerToken() {
        return mintToken(SECRET_BASE64, claims -> { });
    }
}
