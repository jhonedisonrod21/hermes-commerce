package co.com.hermes.calendar.payment.gateway;

/** Sesión de cobro abierta por la pasarela: su referencia y la URL donde el cliente paga. */
public record CheckoutSession(String providerReference, String checkoutUrl) {
}
