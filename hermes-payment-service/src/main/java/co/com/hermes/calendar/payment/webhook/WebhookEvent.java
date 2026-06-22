package co.com.hermes.calendar.payment.webhook;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Evento que envía la pasarela. {@code eventId} da idempotencia; {@code providerReference} casa con el
 * pago; {@code status} indica el desenlace (PAID / FAILED).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WebhookEvent(String eventId, String providerReference, String status) {

    public boolean isPaid() {
        return "PAID".equalsIgnoreCase(status);
    }
}
