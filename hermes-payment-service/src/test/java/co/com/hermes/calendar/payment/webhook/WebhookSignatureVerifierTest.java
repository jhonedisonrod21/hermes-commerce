package co.com.hermes.calendar.payment.webhook;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookSignatureVerifierTest {

    private final WebhookSignatureVerifier verifier = new WebhookSignatureVerifier();
    private static final String SECRET = "tenant-events-secret";

    @Test
    void acceptsSignatureMadeWithTenantSecret() {
        byte[] body = "{\"eventId\":\"evt_1\",\"status\":\"PAID\"}".getBytes(StandardCharsets.UTF_8);
        String signature = verifier.sign(body, SECRET);

        assertThat(verifier.isValid(body, signature, SECRET)).isTrue();
    }

    @Test
    void rejectsTamperedBodyOrWrongSecret() {
        byte[] body = "{\"status\":\"PAID\"}".getBytes(StandardCharsets.UTF_8);
        String signature = verifier.sign(body, SECRET);

        byte[] tampered = "{\"status\":\"FAILED\"}".getBytes(StandardCharsets.UTF_8);
        assertThat(verifier.isValid(tampered, signature, SECRET)).isFalse();
        assertThat(verifier.isValid(body, signature, "other-secret")).isFalse();
    }

    @Test
    void rejectsMissingSignatureOrSecret() {
        byte[] body = "{\"status\":\"PAID\"}".getBytes(StandardCharsets.UTF_8);

        assertThat(verifier.isValid(body, null, SECRET)).isFalse();
        assertThat(verifier.isValid(body, "deadbeef", null)).isFalse();
    }
}
