package co.com.hermes.calendar.payment.web;

import co.com.hermes.calendar.payment.model.Payment;
import co.com.hermes.calendar.payment.model.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** Respuesta del checkout: el pago creado y la URL a la que enviar al cliente a pagar. */
@Schema(description = "Pago creado y URL de checkout a la que redirigir al cliente.")
public record CheckoutResponse(
        @Schema(description = "Id del pago creado.") UUID paymentId,
        @Schema(description = "Estado del pago (PENDING hasta que el webhook lo confirme).") PaymentStatus status,
        @Schema(description = "URL de pago de la pasarela.", example = "http://127.0.0.1:8084/dev/checkout/fake_...") String checkoutUrl) {

    public static CheckoutResponse from(Payment payment) {
        return new CheckoutResponse(payment.getId(), payment.getStatus(), payment.getCheckoutUrl());
    }
}
