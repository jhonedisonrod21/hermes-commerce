package co.com.hermes.calendar.payment.webhook;

/**
 * Evento de pago ya normalizado por el adaptador de la pasarela. {@code eventId} da idempotencia,
 * {@code providerReference} casa con el pago (la referencia que guardamos al abrir el checkout) y
 * {@code outcome} el desenlace. Cada {@code PaymentGatewayPort} lo construye desde el formato crudo de
 * su proveedor (JSON propio del simulador, o {@code data.transaction} de Wompi).
 */
public record WebhookEvent(String eventId, String providerReference, Outcome outcome) {

    /** Desenlace del pago que comunica el proveedor. {@code PENDING} no cambia el estado del pago. */
    public enum Outcome { PAID, FAILED, PENDING }

    public boolean isPaid() {
        return outcome == Outcome.PAID;
    }

    public boolean isFailed() {
        return outcome == Outcome.FAILED;
    }
}
