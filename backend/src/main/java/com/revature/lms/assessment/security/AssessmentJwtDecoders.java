package com.revature.lms.assessment.security;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;
import java.util.Optional;

/**
 * Builds a JWT checker exactly like the Identity module's JwtConfiguration (HS256, Base64 secret of at least
 * 32 bytes, issuer checked, expiry checked). Used only when the Identity module's JwtDecoder bean is absent.
 * It is a plain object, NOT a bean, so it can never clash with the Identity module's beans after the merge.
 */
public final class AssessmentJwtDecoders {

    private AssessmentJwtDecoders() {
    }

    /** Empty when no secret is configured: the app still starts and every call is 401. */
    public static Optional<JwtDecoder> fromSecret(String base64Secret, String issuer) {
        if (base64Secret == null || base64Secret.isBlank()) {
            return Optional.empty();
        }
        byte[] key;
        try {
            key = Base64.getDecoder().decode(base64Secret.trim());
        } catch (IllegalArgumentException notBase64) {
            throw new IllegalStateException("app.security.jwt.secret must be valid Base64.", notBase64);
        }
        if (key.length < 32) {
            throw new IllegalStateException("app.security.jwt.secret must decode to at least 32 bytes.");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalStateException("app.security.jwt.issuer must be set when a JWT secret is set.");
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(new SecretKeySpec(key, "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
        return Optional.of(decoder);
    }
}
