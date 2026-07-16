package co.com.hermes.calendar.payment.web;

import co.com.hermes.calendar.payment.gateway.PayerInfo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

@Schema(description = "Petición PSE para cobrar una cita pendiente: banco elegido y datos del pagador.")
public record CheckoutRequest(
        @NotNull UUID appointmentId,
        @NotBlank @Schema(description = "Código del banco (de /payment/banks).", example = "1022") String financialInstitutionCode,
        @NotNull PayerInfo payer,
        @Schema(description = "Confirmación de que el usuario aceptó los contratos del proveedor (Wompi lo exige).",
                example = "true") Boolean acceptTerms
) {
}
