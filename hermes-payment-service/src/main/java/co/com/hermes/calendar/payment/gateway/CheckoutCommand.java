package co.com.hermes.calendar.payment.gateway;

import java.math.BigDecimal;
import java.util.UUID;

/** Datos que la pasarela necesita para abrir una sesión de cobro. */
public record CheckoutCommand(UUID paymentId, UUID appointmentId, BigDecimal amount, String currency) {
}
