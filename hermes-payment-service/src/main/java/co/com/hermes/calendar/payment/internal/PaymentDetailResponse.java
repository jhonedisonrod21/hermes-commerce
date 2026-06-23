package co.com.hermes.calendar.payment.internal;

import co.com.hermes.calendar.payment.model.Payment;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Detalle de un pago para uso interno (lo consume el servicio de reportes para el comprobante). */
public record PaymentDetailResponse(
        UUID id,
        UUID appointmentId,
        UUID tenantId,
        UUID customerUserId,
        BigDecimal amount,
        String currency,
        String status,
        String provider,
        String providerReference,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public static PaymentDetailResponse from(Payment p) {
        return new PaymentDetailResponse(
                p.getId(), p.getAppointmentId(), p.getTenantId(), p.getCustomerUserId(),
                p.getAmount(), p.getCurrency(), p.getStatus().name(), p.getProvider(),
                p.getProviderReference(), p.getCreatedAt(), p.getUpdatedAt());
    }
}
