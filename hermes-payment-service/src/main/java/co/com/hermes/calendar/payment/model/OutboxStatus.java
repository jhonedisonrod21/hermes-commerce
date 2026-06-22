package co.com.hermes.calendar.payment.model;

/** Estado de un mensaje del outbox. DEAD = se agotaron los reintentos o el destino lo rechazó definitivamente. */
public enum OutboxStatus {
    PENDING,
    SENT,
    DEAD
}
