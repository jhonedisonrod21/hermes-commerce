package co.com.hermes.calendar.payment.webhook;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookSignatureVerifierTest {

    private final WebhookSignatureVerifier verifier = new WebhookSignatureVerifier("super-secret");

    @Test
    void acceptsItsOwnSignature() {
        byte[] body = "{\"eventId\":\"evt_1\",\"status\":\"PAID\"}".getBytes(StandardCharsets.UTF_8);
        String signature = verifier.sign(body);

        assertThat(verifier.isValid(body, signature)).isTrue();
    }

    @Test
    void rejectsTamperedBody() {
        byte[] body = "{\"status\":\"PAID\"}".getBytes(StandardCharsets.UTF_8);
        String signature = verifier.sign(body);
        byte[] tampered = "{\"status\":\"FAILED\"}".getBytes(StandardCharsets.UTF_8);

        assertThat(verifier.isValid(tampered, signature)).isFalse();
    }

    @Test
    void rejectsMissingOrWrongSignature() {
        byte[] body = "{\"status\":\"PAID\"}".getBytes(StandardCharsets.UTF_8);

        assertThat(verifier.isValid(body, null)).isFalse();
        assertThat(verifier.isValid(body, "deadbeef")).isFalse();
    }
}
