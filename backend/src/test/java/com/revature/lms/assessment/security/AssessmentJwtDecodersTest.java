package com.revature.lms.assessment.security;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A wrong JWT configuration stops the app at startup with a clear message, instead of failing on every call. */
class AssessmentJwtDecodersTest {

    private static final String ISSUER = "https://lms.revature.com";
    private static final String GOOD_SECRET = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void noSecretMeansNoDecoder() {
        assertThat(AssessmentJwtDecoders.fromSecret(null, ISSUER)).isEmpty();
        assertThat(AssessmentJwtDecoders.fromSecret("  ", ISSUER)).isEmpty();
    }

    @Test
    void aGoodSecretAndIssuerGiveADecoder() {
        assertThat(AssessmentJwtDecoders.fromSecret(GOOD_SECRET, ISSUER)).isPresent();
    }

    @Test
    void theSecretMustBeBase64() {
        assertThatThrownBy(() -> AssessmentJwtDecoders.fromSecret("not base64 !!", ISSUER))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("valid Base64");
    }

    @Test
    void theSecretMustBeAtLeast32Bytes() {
        String shortSecret = Base64.getEncoder().encodeToString(new byte[31]);
        assertThatThrownBy(() -> AssessmentJwtDecoders.fromSecret(shortSecret, ISSUER))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("32 bytes");
    }

    @Test
    void anIssuerIsRequired() {
        assertThatThrownBy(() -> AssessmentJwtDecoders.fromSecret(GOOD_SECRET, " "))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("issuer");
    }
}
