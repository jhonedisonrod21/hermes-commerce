package co.com.hermes.calendar.payment.model;

/** Ciclo de vida de un pago. PENDING y PAID retienen el "pago vivo" de la cita (no se puede cobrar dos veces). */
public enum PaymentStatus {
    PENDING,
    PAID,
    FAILED,
    EXPIRED,
    CANCELLED
}
