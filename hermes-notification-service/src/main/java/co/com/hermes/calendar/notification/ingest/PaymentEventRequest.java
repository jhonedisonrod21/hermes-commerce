package co.com.hermes.calendar.notification.ingest;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/** Evento de pago oficializado que dispara un recibo. Lo emite payment. */
@Schema(description = "Evento de pago confirmado para notificar el recibo.")
public record PaymentEventRequest(
        @NotNull UUID paymentId,
        @NotNull UUID customerUserId,
        @NotNull BigDecimal amount,
        @NotNull String currency,
        UUID appointmentId
) {
}
