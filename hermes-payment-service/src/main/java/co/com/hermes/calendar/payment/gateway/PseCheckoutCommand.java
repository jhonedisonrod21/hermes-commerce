package co.com.hermes.calendar.payment.gateway;

import java.math.BigDecimal;
import java.util.UUID;

/** Orden de cobro PSE: importe + banco elegido + datos del pagador + URL de retorno. */
public record PseCheckoutCommand(
        UUID paymentId,
        UUID appointmentId,
        BigDecimal amount,
        String currency,
        String financialInstitutionCode,
        PayerInfo payer,
        String returnUrl
) {
}
