package co.com.hermes.calendar.payment.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.UUID;

/** Vista de la cita devuelta por el endpoint interno de scheduling. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AppointmentView(
        UUID id,
        UUID tenantId,
        UUID offeringId,
        UUID customerUserId,
        String status,
        BigDecimal priceAmount,
        String priceCurrency,
        boolean requiresOnlinePayment
) {
    public boolean isPendingPayment() {
        return "PENDING_PAYMENT".equals(status);
    }
}
