package co.com.hermes.calendar.payment.web;

import co.com.hermes.calendar.payment.model.Payment;
import co.com.hermes.calendar.payment.model.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Vista de un pago para el cliente. */
@Schema(description = "Estado de un pago de cita.")
public record PaymentResponse(
        UUID id,
        UUID appointmentId,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        String checkoutUrl,
        OffsetDateTime createdAt
) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getAppointmentId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getCheckoutUrl(),
                payment.getCreatedAt());
    }
}
