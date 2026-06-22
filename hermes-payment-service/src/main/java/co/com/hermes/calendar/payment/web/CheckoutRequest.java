package co.com.hermes.calendar.payment.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

@Schema(description = "Petición para abrir el cobro de una cita que quedó pendiente de pago.")
public record CheckoutRequest(@NotNull UUID appointmentId) {
}
